package com.smartteach.rag.service;

import com.smartteach.common.exception.ApiException;
import com.smartteach.common.ratelimit.RateLimitRule;
import com.smartteach.common.ratelimit.RateLimiter;
import com.smartteach.rag.config.RagProperties;
import com.smartteach.rag.dto.ChatMessage;
import com.smartteach.rag.dto.ChatResponse;
import com.smartteach.rag.dto.DocumentResponse;
import com.smartteach.rag.dto.DocumentsResponse;
import com.smartteach.rag.entity.KbDocument;
import com.smartteach.rag.repository.KbDocumentRepository;
import com.smartteach.user.service.UserService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A Pro teacher's own documents and the chat over them. Listing and deleting stay open after
 * Pro ends, so nobody is locked out of removing their files.
 */
@Service
@RequiredArgsConstructor
public class DocumentService {

    private static final int MAX_TITLE_LENGTH = 200;

    private final KbDocumentRepository documents;
    private final KnowledgeService knowledge;
    private final UserService userService;
    private final RateLimiter rateLimiter;
    private final RagProperties properties;

    @Transactional(readOnly = true)
    public DocumentsResponse list(Long ownerId) {
        List<DocumentResponse> items = documents.findByOwnerIdOrderByCreatedAtDescIdDesc(ownerId).stream()
                .map(DocumentService::toResponse)
                .toList();
        return new DocumentsResponse(knowledge.enabled(), properties.maxDocuments(), properties.maxDocumentChars(),
                items);
    }

    public DocumentResponse uploadText(Long ownerId, String title, String text) {
        return upload(ownerId, title, text);
    }

    /** @param title null to use the file name */
    public DocumentResponse uploadFile(Long ownerId, String fileName, byte[] content, String title) {
        checkAllowed(ownerId);
        String text = DocumentTextExtractor.extract(fileName, content);
        return upload(ownerId, title == null || title.isBlank() ? titleFrom(fileName) : title, text);
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        KbDocument document = documents.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> ApiException.notFound("Document not found"));
        documents.delete(document);
    }

    public ChatResponse chat(Long ownerId, List<ChatMessage> messages) {
        requirePro(ownerId);
        rateLimiter.check(RateLimitRule.DOCUMENT_CHAT, ownerId.toString());
        return knowledge.answer(KnowledgeBase.DOCUMENTS, ownerId, messages);
    }

    private DocumentResponse upload(Long ownerId, String title, String text) {
        checkAllowed(ownerId);
        String cleanTitle = title.strip();
        String cleanText = text.strip();
        if (cleanTitle.isEmpty() || cleanTitle.length() > MAX_TITLE_LENGTH) {
            throw ApiException.badRequest("The title must have 1 to " + MAX_TITLE_LENGTH + " characters");
        }
        if (cleanText.isEmpty()) {
            throw ApiException.badRequest("The document has no text");
        }
        if (cleanText.length() > properties.maxDocumentChars()) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE,
                    "A document can have at most " + properties.maxDocumentChars() + " characters");
        }
        // Not in one transaction with the insert: two uploads at the same moment can both pass and
        // leave the teacher one document over the limit, which does no harm.
        if (documents.countByOwnerId(ownerId) >= properties.maxDocuments()) {
            throw ApiException.conflict("You can keep at most " + properties.maxDocuments()
                    + " documents; delete one first");
        }
        rateLimiter.check(RateLimitRule.DOCUMENT_UPLOAD, ownerId.toString());
        KnowledgeService.Prepared prepared = knowledge.prepare(cleanTitle, cleanText);
        return toResponse(knowledge.store(ownerId, prepared));
    }

    /** Pro and the feature switched on, checked before reading a file. */
    private void checkAllowed(Long ownerId) {
        requirePro(ownerId);
        if (!knowledge.enabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The assistant is not available right now");
        }
    }

    private void requirePro(Long ownerId) {
        if (!userService.hasPro(ownerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Asking your own documents needs the Pro plan");
        }
    }

    private static String titleFrom(String fileName) {
        String name = fileName == null || fileName.isBlank() ? "Tài liệu" : fileName.strip();
        int dot = name.lastIndexOf('.');
        String title = dot > 0 ? name.substring(0, dot) : name;
        return title.length() > MAX_TITLE_LENGTH ? title.substring(0, MAX_TITLE_LENGTH) : title;
    }

    private static DocumentResponse toResponse(KbDocument document) {
        return new DocumentResponse(document.getId(), document.getTitle(), document.getCharCount(),
                document.getChunkCount(), document.getCreatedAt());
    }
}
