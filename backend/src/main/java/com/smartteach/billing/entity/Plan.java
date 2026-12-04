package com.smartteach.billing.entity;

import com.fasterxml.jackson.annotation.JsonValue;

/** The plans for sale. Prices are fixed in code, so a client cannot send its own price. */
public enum Plan {
    PRO_MONTH("pro_month", 30, 50_000),
    PRO_YEAR("pro_year", 365, 500_000);

    private final String value;
    private final int days;
    private final int priceVnd;

    Plan(String value, int days, int priceVnd) {
        this.value = value;
        this.days = days;
        this.priceVnd = priceVnd;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    public int getDays() {
        return days;
    }

    public int getPriceVnd() {
        return priceVnd;
    }

    public static Plan fromValue(String value) {
        for (Plan item : values()) {
            if (item.value.equals(value)) {
                return item;
            }
        }
        throw new IllegalArgumentException("Unknown Plan: " + value);
    }
}
