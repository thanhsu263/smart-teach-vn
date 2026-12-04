package com.smartteach.tool.entity;

import com.fasterxml.jackson.annotation.JsonValue;

/** Who may use a tool. Everyone sees every enabled tool on the page; locked ones show what they need. */
public enum ToolAccess {
    PUBLIC("public"),
    ACCOUNT("account"),
    PRO("pro");

    private final String value;

    ToolAccess(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    public static ToolAccess fromValue(String value) {
        for (ToolAccess item : values()) {
            if (item.value.equals(value)) {
                return item;
            }
        }
        throw new IllegalArgumentException("Unknown ToolAccess: " + value);
    }
}
