package com.smartteach.tool.dto;

/** Patterns shared by the requests; the slug one matches the database check. */
public final class ToolRules {

    public static final String SLUG = "^[a-z0-9]+(-[a-z0-9]+)*$";
    public static final String ICON = "^[a-z][a-z0-9-]{0,29}$";

    private ToolRules() {
    }
}
