package com.smartteach.ai.dto;

/** {@code enabled} is false when no AI provider is configured on the server. */
public record AiQuotaResponse(boolean enabled, long used, int limit) {
}
