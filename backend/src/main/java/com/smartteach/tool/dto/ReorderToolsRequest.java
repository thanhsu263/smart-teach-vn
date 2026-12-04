package com.smartteach.tool.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** @param ids every tool id, in the new order */
public record ReorderToolsRequest(@NotEmpty List<@NotNull Long> ids) {
}
