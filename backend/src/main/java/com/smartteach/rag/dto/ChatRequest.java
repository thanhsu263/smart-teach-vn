package com.smartteach.rag.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The conversation so far, oldest first, ending with the new question; the client drops older messages. */
public record ChatRequest(@NotEmpty @Size(max = 10) List<@Valid ChatMessage> messages) {
}
