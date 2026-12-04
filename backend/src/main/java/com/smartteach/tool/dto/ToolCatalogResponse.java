package com.smartteach.tool.dto;

import java.util.List;

/** @param userToolsEnabled the admin lets signed-in teachers add their own tools (not built yet) */
public record ToolCatalogResponse(List<ToolResponse> tools, boolean userToolsEnabled) {
}
