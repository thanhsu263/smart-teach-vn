package com.smartteach.assignment.dto;

import java.time.Instant;

/**
 * PUT the file to {@code uploadUrl} with the same Content-Type before {@code expiresAt}, then call
 * {@code /files/{fileId}/complete}. Until then the file is not part of the answer.
 */
public record UploadResponse(Long fileId, String uploadUrl, Instant expiresAt) {
}
