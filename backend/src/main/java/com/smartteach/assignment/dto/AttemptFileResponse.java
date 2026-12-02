package com.smartteach.assignment.dto;

/** A file attached to the essay at {@code position}. */
public record AttemptFileResponse(Long id, int position, String fileName, String contentType, long sizeBytes) {
}
