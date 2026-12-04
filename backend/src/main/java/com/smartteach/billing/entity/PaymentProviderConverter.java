package com.smartteach.billing.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class PaymentProviderConverter implements AttributeConverter<PaymentProvider, String> {

    @Override
    public String convertToDatabaseColumn(PaymentProvider item) {
        return item == null ? null : item.getValue();
    }

    @Override
    public PaymentProvider convertToEntityAttribute(String value) {
        return value == null ? null : PaymentProvider.fromValue(value);
    }
}
