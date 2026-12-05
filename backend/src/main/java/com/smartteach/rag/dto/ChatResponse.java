package com.smartteach.rag.dto;

import java.util.List;

/** The reply, and the passages it was written from: the [n] markers in the answer point to them. */
public record ChatResponse(String answer, List<SourceResponse> sources) {
}
