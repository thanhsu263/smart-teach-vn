package com.smartteach.ai.service;

import com.smartteach.ai.config.AiProperties;
import com.smartteach.ai.dto.AiQuotaResponse;
import com.smartteach.ai.dto.GenerationResponse;
import com.smartteach.ai.dto.RejectedQuestion;
import com.smartteach.ai.entity.GenerationJob;
import com.smartteach.ai.repository.GenerationJobRepository;
import com.smartteach.common.exception.ApiException;
import com.smartteach.common.ratelimit.RateLimitRule;
import com.smartteach.common.ratelimit.RateLimiter;
import com.smartteach.quiz.dto.QuestionRequest;
import com.smartteach.quiz.entity.QuestionKind;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * AI question drafts: checks quota and input, stores a job, runs the AI call in the background and
 * reports progress over SSE. Drafts only live in the job; they reach a quiz only when the teacher
 * saves them from the quiz editor.
 */
@Slf4j
@Service
public class GenerationService {

    /** All kinds that can be checked automatically; essay is only used when asked for. */
    static final Set<QuestionKind> DEFAULT_KINDS =
            EnumSet.of(QuestionKind.SINGLE, QuestionKind.MULTI, QuestionKind.TRUE_FALSE, QuestionKind.SHORT_TEXT);
    static final int MIN_COUNT = 1;
    static final int MAX_COUNT = 20;
    static final String PDF_MAGIC = "%PDF-";
    static final String RESTART_ERROR = "Interrupted by a server restart, please try again";
    private static final TypeReference<List<QuestionRequest>> QUESTIONS = new TypeReference<>() { };
    private static final TypeReference<List<RejectedQuestion>> REJECTED = new TypeReference<>() { };
    private static final String GENERIC_ERROR = "The AI service did not answer, please try again later";

    private final GenerationJobRepository jobRepository;
    private final GenerationEvents events;
    private final DraftValidator draftValidator;
    private final AiProperties properties;
    private final RateLimiter rateLimiter;
    private final Clock clock;
    private final JsonMapper jsonMapper;
    private final QuestionGenerator generator;
    // Two at a time: AI calls are slow and cost money, so a burst waits in the queue instead.
    private final ExecutorService executor =
            Executors.newFixedThreadPool(2, Thread.ofPlatform().name("ai-generation-", 0).factory());

    public GenerationService(GenerationJobRepository jobRepository, GenerationEvents events,
                             DraftValidator draftValidator, AiProperties properties, RateLimiter rateLimiter,
                             Clock clock, JsonMapper jsonMapper, ObjectProvider<QuestionGenerator> generator) {
        this.jobRepository = jobRepository;
        this.events = events;
        this.draftValidator = draftValidator;
        this.properties = properties;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
        this.jsonMapper = jsonMapper;
        this.generator = generator.getIfAvailable();
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    /** Jobs that were queued or running when the server stopped would otherwise wait forever. */
    @EventListener(ApplicationReadyEvent.class)
    public void failInterruptedJobs() {
        int failed = jobRepository.failUnfinished(RESTART_ERROR, clock.instant());
        if (failed > 0) {
            log.info("AI: marked {} interrupted jobs as failed", failed);
        }
    }

    public AiQuotaResponse quota(Long ownerId, String email) {
        return new AiQuotaResponse(generator != null, usedToday(ownerId), dailyLimit(email));
    }

    public GenerationResponse fromText(Long ownerId, String email, String text, int count, Set<QuestionKind> kinds) {
        return start(ownerId, email, SourceMaterial.ofText(text.strip()), count, kinds);
    }

    public GenerationResponse fromPdf(Long ownerId, String email, byte[] pdf, int count, Set<QuestionKind> kinds) {
        if (pdf.length < PDF_MAGIC.length()
                || !new String(pdf, 0, PDF_MAGIC.length(), StandardCharsets.US_ASCII).equals(PDF_MAGIC)) {
            throw ApiException.badRequest("The file is not a PDF");
        }
        return start(ownerId, email, SourceMaterial.ofPdf(pdf), count, kinds);
    }

    public GenerationResponse get(Long ownerId, Long jobId) {
        return toResponse(findOwned(ownerId, jobId));
    }

    public SseEmitter subscribe(Long ownerId, Long jobId) {
        findOwned(ownerId, jobId);
        return events.subscribe(jobId, () -> get(ownerId, jobId));
    }

    private GenerationResponse start(Long ownerId, String email, SourceMaterial source, int count,
                                     Set<QuestionKind> requestedKinds) {
        if (generator == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI question drafts are not enabled on this server");
        }
        if (count < MIN_COUNT || count > MAX_COUNT) {
            throw ApiException.badRequest("Ask for between 1 and 20 questions");
        }
        Set<QuestionKind> kinds = requestedKinds == null || requestedKinds.isEmpty()
                ? DEFAULT_KINDS : EnumSet.copyOf(requestedKinds);
        rateLimiter.check(RateLimitRule.AI_GENERATE, ownerId.toString());
        int limit = dailyLimit(email);
        if (usedToday(ownerId) >= limit) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Daily limit reached (" + limit + " per day), try again tomorrow");
        }

        String sourceKind = source.isPdf() ? GenerationJob.SOURCE_PDF : GenerationJob.SOURCE_TEXT;
        GenerationJob job = jobRepository.save(new GenerationJob(ownerId, sourceKind, count, clock.instant()));
        Long jobId = job.getId();
        executor.submit(() -> run(jobId, source, count, kinds));
        return toResponse(job);
    }

    /** Runs on the executor thread. Every outcome ends in done or failed, never an exception. */
    void run(Long jobId, SourceMaterial source, int count, Set<QuestionKind> kinds) {
        GenerationJob job = jobRepository.findById(jobId).orElseThrow();
        job.start();
        publish(jobRepository.save(job));
        try {
            List<QuestionRequest> drafts = generator.generate(source, count, kinds);
            List<QuestionRequest> accepted = new ArrayList<>();
            List<RejectedQuestion> rejected = new ArrayList<>();
            for (int i = 0; i < drafts.size(); i++) {
                QuestionRequest draft = drafts.get(i);
                List<String> problems = draftValidator.problems(draft, kinds);
                if (!problems.isEmpty()) {
                    rejected.add(new RejectedQuestion(i, draft.prompt(), problems));
                } else if (accepted.size() < count) {
                    accepted.add(draft);
                }
            }
            if (accepted.isEmpty()) {
                throw new GenerationFailedException("None of the AI's questions passed the checks");
            }
            job.finish(jsonMapper.writeValueAsString(accepted), jsonMapper.writeValueAsString(rejected),
                    clock.instant());
            log.info("AI: job {} done, {} drafts kept, {} dropped", jobId, accepted.size(), rejected.size());
        } catch (GenerationFailedException e) {
            log.info("AI: job {} failed: {}", jobId, e.getMessage());
            job.fail(e.getMessage(), clock.instant());
        } catch (RuntimeException e) {
            log.warn("AI: job {} failed", jobId, e);
            job.fail(GENERIC_ERROR, clock.instant());
        }
        publish(jobRepository.save(job));
    }

    private void publish(GenerationJob job) {
        events.publish(toResponse(job));
    }

    private GenerationJob findOwned(Long ownerId, Long jobId) {
        return jobRepository.findByIdAndOwnerId(jobId, ownerId)
                .orElseThrow(() -> ApiException.notFound("Generation not found"));
    }

    private long usedToday(Long ownerId) {
        Instant startOfDay = LocalDate.now(clock.withZone(properties.quotaZone()))
                .atStartOfDay(properties.quotaZone()).toInstant();
        return jobRepository.countByOwnerIdAndCreatedAtGreaterThanEqual(ownerId, startOfDay);
    }

    /** The public demo account shares one login between strangers, so it gets far fewer calls. */
    private int dailyLimit(String email) {
        return email != null && email.equalsIgnoreCase(properties.demoEmail())
                ? properties.demoDailyQuota() : properties.dailyQuota();
    }

    private GenerationResponse toResponse(GenerationJob job) {
        return new GenerationResponse(job.getId(), job.getStatus(), job.getSourceKind(), job.getQuestionCount(),
                readList(job.getQuestions(), QUESTIONS),
                readList(job.getRejected(), REJECTED),
                job.getError(), job.getCreatedAt(), job.getFinishedAt());
    }

    private <T> List<T> readList(String json, TypeReference<List<T>> type) {
        return json == null ? List.of() : jsonMapper.readValue(json, type);
    }
}
