package com.smartteach.tool.dto;

import com.smartteach.tool.entity.ToolAccess;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Slug and kind never change: the slug is part of links teachers saved.
 *
 * @param url ignored for built-in tools, required for the others
 */
public record UpdateToolRequest(
        @NotBlank @Size(max = 60) String name,
        @Size(max = 200) String description,
        @NotBlank @Pattern(regexp = ToolRules.ICON, message = "must be an icon name") String icon,
        @Size(max = 500) String url,
        @NotNull ToolAccess access,
        @NotNull Boolean enabled,
        Long version) {
}
