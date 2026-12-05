package com.smartteach.rag.dto;

/** Whether the help bot works on this server; the frontend hides its button when not. */
public record HelpStatusResponse(boolean enabled) {
}
