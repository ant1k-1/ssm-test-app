package com.example.ssmtestapp.app.api.deal.exception;

public class UnsupportedDealTypeException extends RuntimeException {
    private static final String MESSAGE_TEMPLATE = "Запрашиваемый тип продукта не поддерживается: %s";

    public UnsupportedDealTypeException(String dealType) {
        super(MESSAGE_TEMPLATE.formatted(dealType));
    }
}
