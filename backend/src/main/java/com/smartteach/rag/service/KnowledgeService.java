package com.smartteach.rag.service;

import com.smartteach.common.exception.ApiException;
import com.smartteach.common.security.Hashing;
import com.smartteach.rag.config.RagProperties;
import com.smartteach.rag.dto.ChatMessage;
import com.smartteach.rag.dto.ChatResponse;
import com.smartteach.rag.dto.SourceResponse;
import com.smartteach.rag.entity.KbDocument;
import com.smartteach.rag.repository.ChunkStore;
import com.smartteach.rag.repository.KbDocumentRepository;
import com.smartteach.rag.repository.Passage;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Retrieval-augmented generation in three steps: split a document into chunks and embed them
 * ({@link #prepare}, {@link #store}); embed the question and find the closest chunks; let the
 * answerer write a reply from those chunks only ({@link #answer}).
 */
@Slf4j
@Service
public class KnowledgeService {

    static final int MAX_QUESTION_CHARS = 1000;
    static final String NOTHING_FOUND =
            "Mình chưa tìm thấy thông tin nào liên quan trong tài liệu, bạn thử hỏi cách khác nhé.";
    private static final int EXCERPT_LENGTH = 300;

    private final KbDocumentRepository documents;
    private final ChunkStore chunks;
    private final RagProperties properties;
    private final Clock clock;
    private final Embedder embedder;
    private final Answerer answerer;

    public KnowledgeService(KbDocumentRepository documents, ChunkStore chunks, RagProperties properties, Clock clock,
                            ObjectProvider<Embedder> embedder, ObjectProvider<Answerer> answerer) {
        this.documents = documents;
        this.chunks = chunks;
        this.properties = properties;
        this.clock = clock;
        this.embedder = embedder.getIfAvailable();
        this.answerer = answerer.getIfAvailable();
    }

    /** A document split and embedded, ready to be saved. */
    public record Prepared(String title, String text, List<String> chunks, List<float[]> vectors, String model) {

        String contentHash() {
            return Hashing.sha256Hex(text);
        }
    }

    /** Both an embeddings provider and an AI provider are configured. */
    public boolean enabled() {
        return embedder != null && answerer != null;
    }

    public String model() {
        requireEnabled();
        return embedder.model();
    }

    /**
     * Splits and embeds a text. Not in a transaction on purpose: the call to the embeddings API can
     * take seconds and should not hold a database connection meanwhile.
     */
    public Prepared prepare(String title, String text) {
        requireEnabled();
        List<String> pieces = TextChunker.split(text);
        if (pieces.isEmpty()) {
            throw ApiException.badRequest("The document has no text");
        }
        // The title goes into each vector, so "Chương 2" in the title still helps find its chunks.
        List<String> embedded = pieces.stream().map(piece -> title + "\n" + piece).toList();
        List<float[]> vectors = callProvider(() -> embedder.embedDocuments(embedded));
        return new Prepared(title, text, pieces, vectors, embedder.model());
    }

    @Transactional
    public KbDocument store(Long ownerId, Prepared prepared) {
        KbDocument document = documents.save(new KbDocument(ownerId, prepared.title(), prepared.contentHash(),
                prepared.text().length(), prepared.chunks().size(), prepared.model(), clock.instant()));
        chunks.insert(document.getId(), prepared.chunks(), prepared.vectors());
        return document;
    }

    /** Replaces the given pages of the help guide and removes the old ones in {@code dropped}. */
    @Transactional
    public void replaceGuidePages(List<Prepared> pages, Collection<String> dropped) {
        chunks.lockGuide();
        List<String> titles = new ArrayList<>(dropped);
        pages.forEach(page -> titles.add(page.title()));
        if (!titles.isEmpty()) {
            documents.deleteGuidePages(titles);
        }
        pages.forEach(page -> store(null, page));
    }

    /**
     * Answers the last message of a conversation from the help guide ({@code ownerId} null) or from
     * one teacher's documents.
     */
    public ChatResponse answer(KnowledgeBase base, Long ownerId, List<ChatMessage> messages) {
        requireEnabled();
        checkTurns(messages);
        String question = messages.getLast().content().strip();
        if (question.length() > MAX_QUESTION_CHARS) {
            throw ApiException.badRequest("Ask in at most " + MAX_QUESTION_CHARS + " characters");
        }

        float[] query = callProvider(() -> embedder.embedQuery(question));
        List<Passage> passages = chunks.nearest(ownerId, embedder.model(), query, properties.topK());
        if (passages.isEmpty()) {
            return new ChatResponse(NOTHING_FOUND, List.of());
        }
        List<ChatMessage> history = messages.subList(0, messages.size() - 1);
        String answer = callProvider(() -> answerer.answer(base, history, question, passages));

        List<SourceResponse> sources = new ArrayList<>();
        for (int i = 0; i < passages.size(); i++) {
            sources.add(new SourceResponse(i + 1, passages.get(i).title(), excerpt(passages.get(i).content())));
        }
        return new ChatResponse(answer, sources);
    }

    /** User and assistant take turns, starting and ending with the user. */
    private static void checkTurns(List<ChatMessage> messages) {
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i).fromUser() != (i % 2 == 0)) {
                throw ApiException.badRequest("Messages must alternate, starting with the user");
            }
        }
        if (!messages.getLast().fromUser()) {
            throw ApiException.badRequest("The last message must be the user's question");
        }
    }

    private static String excerpt(String content) {
        return content.length() > EXCERPT_LENGTH ? content.substring(0, EXCERPT_LENGTH) + "…" : content;
    }

    private void requireEnabled() {
        if (!enabled()) {
            throw unavailable();
        }
    }

    /** A failing provider (down, timeout, bad key) becomes a 503 with no details for the client. */
    private static <T> T callProvider(Supplier<T> call) {
        try {
            return call.get();
        } catch (ApiException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("RAG: provider call failed", e);
            throw unavailable();
        }
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The assistant is not available right now");
    }
}
