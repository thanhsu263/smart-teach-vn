package com.smartteach.rag.dto;

import java.time.Instant;

public record DocumentResponse(Long id, String title, int charCount, int chunkCount, Instant createdAt) {
}
