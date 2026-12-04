package com.smartteach.billing.entity;

import com.fasterxml.jackson.annotation.JsonValue;

/** A new order is pending until it is paid or cancelled; both are final. */
public enum OrderStatus {
    PENDING("pending"),
    PAID("paid"),
    CANCELLED("cancelled");

    private final String value;

    OrderStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    public static OrderStatus fromValue(String value) {
        for (OrderStatus item : values()) {
            if (item.value.equals(value)) {
                return item;
            }
        }
        throw new IllegalArgumentException("Unknown OrderStatus: " + value);
    }
}
