package com.smartteach.rag.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Pasted text. The length limit ({@code app.rag.max-document-chars}) is checked by the service. */
public record TextDocumentRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank String text) {
}
