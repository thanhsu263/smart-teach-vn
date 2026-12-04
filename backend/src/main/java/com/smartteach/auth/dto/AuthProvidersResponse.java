package com.smartteach.auth.dto;

/** @param googleClientId shown to the browser to draw Google's button; null when Google sign-in is off */
public record AuthProvidersResponse(String googleClientId) {
}
