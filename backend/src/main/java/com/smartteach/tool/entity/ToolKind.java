package com.smartteach.tool.entity;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ToolKind {
    /** Code in the frontend; the slug picks the component. */
    BUILT_IN("built_in"),
    /** An https page opened in a new tab. */
    LINK("link"),
    /** An https page shown in an iframe; its host must be on the allowed list. */
    EMBED("embed");

    private final String value;

    ToolKind(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    public static ToolKind fromValue(String value) {
        for (ToolKind item : values()) {
            if (item.value.equals(value)) {
                return item;
            }
        }
        throw new IllegalArgumentException("Unknown ToolKind: " + value);
    }
}
