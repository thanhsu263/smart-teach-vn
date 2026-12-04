package com.smartteach.admin.dto;

/** App-wide switches an admin changes at runtime (besides keep-alive, which has its own status). */
public record AppSettings(boolean userToolsEnabled) {
}
