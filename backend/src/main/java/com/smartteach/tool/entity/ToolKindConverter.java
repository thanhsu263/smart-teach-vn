package com.smartteach.tool.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class ToolKindConverter implements AttributeConverter<ToolKind, String> {

    @Override
    public String convertToDatabaseColumn(ToolKind item) {
        return item == null ? null : item.getValue();
    }

    @Override
    public ToolKind convertToEntityAttribute(String value) {
        return value == null ? null : ToolKind.fromValue(value);
    }
}
