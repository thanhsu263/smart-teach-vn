package com.smartteach.rag.controller;

import com.smartteach.common.security.CurrentUser;
import com.smartteach.rag.dto.ChatRequest;
import com.smartteach.rag.dto.ChatResponse;
import com.smartteach.rag.dto.DocumentResponse;
import com.smartteach.rag.dto.DocumentsResponse;
import com.smartteach.rag.dto.TextDocumentRequest;
import com.smartteach.rag.service.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Documents", description = "Pro: upload documents and ask questions about them")
public class DocumentController {

    private final DocumentService documentService;

    @GetMapping
    @Operation(summary = "My documents, newest first, with the limits")
    public DocumentsResponse list(@AuthenticationPrincipal Jwt jwt) {
        return documentService.list(CurrentUser.id(jwt));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Pro: add pasted text as a document",
            description = "403 without Pro, 409 at the document limit, 413 over the character limit.")
    public DocumentResponse addText(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TextDocumentRequest request) {
        return documentService.uploadText(CurrentUser.id(jwt), request.title(), request.text());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Pro: upload a .txt, .md (UTF-8) or .docx file of at most 2 MB",
            description = "The title defaults to the file name. Same errors as pasted text.")
    public DocumentResponse addFile(@AuthenticationPrincipal Jwt jwt,
                                    @RequestPart("file") MultipartFile file,
                                    @RequestParam(required = false) String title) throws IOException {
        return documentService.uploadFile(CurrentUser.id(jwt), file.getOriginalFilename(), file.getBytes(), title);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete one of my documents (works after Pro ends too)")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        documentService.delete(CurrentUser.id(jwt), id);
    }

    @PostMapping("/chat")
    @Operation(summary = "Pro: answer the last message from my documents, citing passages as [1], [2]...",
            description = "Same conversation rules as the help bot. 403 without Pro.")
    public ChatResponse chat(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChatRequest request) {
        return documentService.chat(CurrentUser.id(jwt), request.messages());
    }
}
