package com.smartteach.assignment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** What the browser knows about the file before uploading it; the server checks the real bytes later. */
public record UploadRequest(@NotBlank @Size(max = 200) String fileName,
                            @NotBlank @Size(max = 100) String contentType,
                            @Positive long size) {
}
