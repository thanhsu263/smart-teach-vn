package com.smartteach.tool.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class ToolAccessConverter implements AttributeConverter<ToolAccess, String> {

    @Override
    public String convertToDatabaseColumn(ToolAccess item) {
        return item == null ? null : item.getValue();
    }

    @Override
    public ToolAccess convertToEntityAttribute(String value) {
        return value == null ? null : ToolAccess.fromValue(value);
    }
}
