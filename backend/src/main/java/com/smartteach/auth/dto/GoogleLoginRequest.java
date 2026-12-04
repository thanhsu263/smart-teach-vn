package com.smartteach.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param credential the ID token (a JWT) from Google's sign-in button */
public record GoogleLoginRequest(@NotBlank @Size(max = 4096) String credential) {
}
