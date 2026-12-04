package com.smartteach.admin.dto;

import jakarta.validation.constraints.NotNull;

public record AppSettingsRequest(@NotNull Boolean userToolsEnabled) {
}
