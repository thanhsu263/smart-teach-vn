package com.smartteach.tool.dto;

import com.smartteach.tool.entity.Tool;
import com.smartteach.tool.entity.ToolAccess;
import com.smartteach.tool.entity.ToolKind;

public record AdminToolResponse(
        Long id,
        String slug,
        ToolKind kind,
        String name,
        String description,
        String icon,
        String url,
        ToolAccess access,
        boolean enabled,
        int position,
        long version) {

    public static AdminToolResponse of(Tool tool) {
        return new AdminToolResponse(tool.getId(), tool.getSlug(), tool.getKind(), tool.getName(),
                tool.getDescription(), tool.getIcon(), tool.getUrl(), tool.getAccess(), tool.isEnabled(),
                tool.getPosition(), tool.getVersion());
    }
}
