package com.smartteach.ai.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class GenerationStatusConverter implements AttributeConverter<GenerationStatus, String> {

    @Override
    public String convertToDatabaseColumn(GenerationStatus item) {
        return item == null ? null : item.getValue();
    }

    @Override
    public GenerationStatus convertToEntityAttribute(String value) {
        return value == null ? null : GenerationStatus.fromValue(value);
    }
}
