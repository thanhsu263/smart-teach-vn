package com.smartteach.billing.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class PlanConverter implements AttributeConverter<Plan, String> {

    @Override
    public String convertToDatabaseColumn(Plan item) {
        return item == null ? null : item.getValue();
    }

    @Override
    public Plan convertToEntityAttribute(String value) {
        return value == null ? null : Plan.fromValue(value);
    }
}
