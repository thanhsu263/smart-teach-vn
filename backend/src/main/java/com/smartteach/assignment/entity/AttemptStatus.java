package com.smartteach.assignment.entity;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * An attempt is invalidated when the student's access code is replaced. A submitted attempt with
 * an essay answer waits in {@code pending_review} until the teacher has marked every essay.
 */
public enum AttemptStatus {
    IN_PROGRESS("in_progress"),
    PENDING_REVIEW("pending_review"),
    SUBMITTED("submitted"),
    INVALIDATED("invalidated");

    private final String value;

    AttemptStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    public static AttemptStatus fromValue(String value) {
        for (AttemptStatus item : values()) {
            if (item.value.equals(value)) {
                return item;
            }
        }
        throw new IllegalArgumentException("Unknown AttemptStatus: " + value);
    }

    /** Handed in, whether or not the teacher has finished grading it. */
    public boolean isHandedIn() {
        return this == PENDING_REVIEW || this == SUBMITTED;
    }
}
