package com.smartteach.rag.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** One message of the conversation. The server keeps no chat history; the client sends it each time. */
public record ChatMessage(
        @NotBlank @Pattern(regexp = "user|assistant") String role,
        @NotBlank @Size(max = 4000) String content) {

    public static final String USER = "user";

    public boolean fromUser() {
        return USER.equals(role);
    }
}
