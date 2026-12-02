package com.smartteach.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.smartteach.ai.config.AiProperties;
import com.smartteach.ai.entity.GenerationJob;
import com.smartteach.ai.entity.GenerationStatus;
import com.smartteach.ai.repository.GenerationJobRepository;
import com.smartteach.common.exception.ApiException;
import com.smartteach.common.ratelimit.RateLimiter;
import com.smartteach.quiz.dto.OptionRequest;
import com.smartteach.quiz.dto.QuestionRequest;
import com.smartteach.quiz.entity.QuestionKind;
import jakarta.validation.Validation;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.json.JsonMapper;

class GenerationServiceTest {

    private static final String DEMO = "demo@smartteach.vn";
    // 2026-12-01 18:30 UTC is already 2026-12-02 01:30 in Vietnam.
    private static final Instant NOW = Instant.parse("2026-12-01T18:30:00Z");
    private static final Set<QuestionKind> SINGLE = Set.of(QuestionKind.SINGLE);

    private final GenerationJobRepository repository = mock(GenerationJobRepository.class);
    private final GenerationEvents events = mock(GenerationEvents.class);
    private final QuestionGenerator generator = mock(QuestionGenerator.class);
    private final AiProperties properties =
            new AiProperties("fake", "", "model", 10, 2, DEMO, ZoneId.of("Asia/Ho_Chi_Minh"));
    private final DraftValidator validator =
            new DraftValidator(Validation.buildDefaultValidatorFactory().getValidator());
    private GenerationService service;

    @BeforeEach
    void setUp() {
        service = create(generator);
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        service.shutdown();
    }

    @Test
    void featureIsOffWithoutAProvider() {
        GenerationService off = create(null);

        assertThat(off.quota(1L, "a@b.c").enabled()).isFalse();
        assertThatThrownBy(() -> off.fromText(1L, "a@b.c", "x".repeat(200), 3, SINGLE))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        off.shutdown();
    }

    @Test
    void demoAccountHasTheSmallQuotaCountedFromLocalMidnight() {
        Instant vietnamMidnight = Instant.parse("2026-12-01T17:00:00Z");
        when(repository.countByOwnerIdAndCreatedAtGreaterThanEqual(1L, vietnamMidnight)).thenReturn(2L);

        assertThat(service.quota(1L, "Demo@SmartTeach.vn").limit()).isEqualTo(2);
        assertThat(service.quota(1L, "teacher@school.vn").limit()).isEqualTo(10);
        assertThatThrownBy(() -> service.fromText(1L, DEMO, "x".repeat(200), 3, SINGLE))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        verify(repository, never()).save(any());
    }

    @Test
    void countAndPdfAreChecked() {
        assertThatThrownBy(() -> service.fromText(1L, null, "x".repeat(200), 0, SINGLE))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.fromPdf(1L, null, "%PD".getBytes(StandardCharsets.US_ASCII), 3, SINGLE))
                .hasMessage("The file is not a PDF");
    }

    @Test
    void runKeepsValidDraftsUpToTheCountAndReportsTheRest() {
        GenerationJob job = job();
        QuestionRequest good = single("Đúng?", true, false);
        QuestionRequest twoCorrect = single("Hai đáp án?", true, true);
        QuestionRequest wrongKind = new QuestionRequest(QuestionKind.SHORT_TEXT, "Tên?", null, null, null,
                List.of("An"), null);
        when(generator.generate(any(), eq(2), eq(SINGLE)))
                .thenReturn(List.of(good, twoCorrect, wrongKind, good, good));

        service.run(7L, SourceMaterial.ofText("text"), 2, SINGLE);

        assertThat(job.getStatus()).isEqualTo(GenerationStatus.DONE);
        var response = service.get(5L, 7L);
        assertThat(response.questions()).hasSize(2);
        assertThat(response.rejected()).extracting("index").containsExactly(1, 2);
        assertThat(response.rejected().get(1).reasons()).containsExactly("kind: short_text was not asked for");
        verify(events, times(2)).publish(any());
    }

    @Test
    void runFailsWhenNoDraftPasses() {
        GenerationJob job = job();
        when(generator.generate(any(), anyInt(), any())).thenReturn(List.of(single("?", true, true)));

        service.run(7L, SourceMaterial.ofText("text"), 1, SINGLE);

        assertThat(job.getStatus()).isEqualTo(GenerationStatus.FAILED);
        assertThat(job.getError()).isEqualTo("None of the AI's questions passed the checks");
    }

    @Test
    void unexpectedErrorsBecomeAGenericMessage() {
        GenerationJob job = job();
        when(generator.generate(any(), anyInt(), any())).thenThrow(new IllegalStateException("secret detail"));

        service.run(7L, SourceMaterial.ofText("text"), 1, SINGLE);

        assertThat(job.getStatus()).isEqualTo(GenerationStatus.FAILED);
        assertThat(job.getError()).doesNotContain("secret");
    }

    @Test
    void interruptedJobsAreFailedOnStartup() {
        service.failInterruptedJobs();

        verify(repository).failUnfinished(GenerationService.RESTART_ERROR, NOW);
    }

    private GenerationService create(QuestionGenerator provider) {
        @SuppressWarnings("unchecked")
        ObjectProvider<QuestionGenerator> generators = mock(ObjectProvider.class);
        when(generators.getIfAvailable()).thenReturn(provider);
        return new GenerationService(repository, events, validator, properties, mock(RateLimiter.class),
                Clock.fixed(NOW, ZoneOffset.UTC), JsonMapper.builder().build(), generators);
    }

    private GenerationJob job() {
        GenerationJob job = new GenerationJob(5L, GenerationJob.SOURCE_TEXT, 2, NOW);
        when(repository.findById(7L)).thenReturn(Optional.of(job));
        when(repository.findByIdAndOwnerId(anyLong(), eq(5L))).thenReturn(Optional.of(job));
        return job;
    }

    private static QuestionRequest single(String prompt, boolean first, boolean second) {
        return new QuestionRequest(QuestionKind.SINGLE, prompt, null, null,
                List.of(new OptionRequest("A", first), new OptionRequest("B", second)), null, null);
    }
}
