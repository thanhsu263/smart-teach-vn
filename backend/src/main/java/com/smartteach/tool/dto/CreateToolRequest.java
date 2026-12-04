package com.smartteach.tool.dto;

import com.smartteach.tool.entity.ToolAccess;
import com.smartteach.tool.entity.ToolKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Admins add link or embed tools; built-in ones come with the code. */
public record CreateToolRequest(
        @NotBlank @Size(max = 40) @Pattern(regexp = ToolRules.SLUG, message = "must be lowercase words joined by -")
        String slug,
        @NotNull ToolKind kind,
        @NotBlank @Size(max = 60) String name,
        @Size(max = 200) String description,
        @NotBlank @Pattern(regexp = ToolRules.ICON, message = "must be an icon name") String icon,
        @NotBlank @Size(max = 500) String url,
        @NotNull ToolAccess access) {
}
