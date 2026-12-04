package com.smartteach.tool.dto;

import java.time.Instant;
import tools.jackson.databind.JsonNode;

/** All fields are null when nothing has been saved for the tool yet. */
public record ToolDataResponse(JsonNode data, Long version, Instant updatedAt) {

    public static final ToolDataResponse EMPTY = new ToolDataResponse(null, null, null);
}
