package com.smartteach.billing.entity;

import com.fasterxml.jackson.annotation.JsonValue;

/** Who confirmed the order: the fake gateway (local and demo) or an admin by hand. */
public enum PaymentProvider {
    FAKE("fake"),
    ADMIN("admin");

    private final String value;

    PaymentProvider(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    public static PaymentProvider fromValue(String value) {
        for (PaymentProvider item : values()) {
            if (item.value.equals(value)) {
                return item;
            }
        }
        throw new IllegalArgumentException("Unknown PaymentProvider: " + value);
    }
}
