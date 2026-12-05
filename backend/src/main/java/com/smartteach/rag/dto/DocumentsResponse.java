package com.smartteach.rag.dto;

import java.util.List;

/**
 * @param enabled whether this server can embed and answer at all
 * @param limit   how many documents a teacher may keep
 */
public record DocumentsResponse(boolean enabled, int limit, int maxChars, List<DocumentResponse> documents) {
}
