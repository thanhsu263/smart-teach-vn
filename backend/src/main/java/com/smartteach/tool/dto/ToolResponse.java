package com.smartteach.tool.dto;

import com.smartteach.tool.entity.Tool;
import com.smartteach.tool.entity.ToolAccess;
import com.smartteach.tool.entity.ToolKind;

/**
 * A tool on the public page.
 *
 * @param url    null when locked, so a link or embed cannot be opened by someone without access
 * @param locked the viewer lacks the access the tool needs; the page shows it greyed out
 */
public record ToolResponse(
        String slug,
        ToolKind kind,
        String name,
        String description,
        String icon,
        ToolAccess access,
        String url,
        boolean locked) {

    public static ToolResponse of(Tool tool, boolean locked) {
        return new ToolResponse(tool.getSlug(), tool.getKind(), tool.getName(), tool.getDescription(),
                tool.getIcon(), tool.getAccess(), locked ? null : tool.getUrl(), locked);
    }
}
