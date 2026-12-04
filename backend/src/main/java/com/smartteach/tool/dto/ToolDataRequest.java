package com.smartteach.tool.dto;

import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;

/**
 * @param data    the tool's lists and settings, a JSON object
 * @param version from the last load or save; null overwrites (see ApiException.checkVersion)
 */
public record ToolDataRequest(@NotNull JsonNode data, Long version) {
}
