package com.smartteach.ai.entity;

import com.fasterxml.jackson.annotation.JsonValue;

public enum GenerationStatus {
    QUEUED("queued"),
    RUNNING("running"),
    DONE("done"),
    FAILED("failed");

    private final String value;

    GenerationStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    public static GenerationStatus fromValue(String value) {
        for (GenerationStatus item : values()) {
            if (item.value.equals(value)) {
                return item;
            }
        }
        throw new IllegalArgumentException("Unknown GenerationStatus: " + value);
    }

    public boolean isFinished() {
        return this == DONE || this == FAILED;
    }
}
