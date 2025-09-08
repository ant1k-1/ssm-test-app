package com.example.ssmtestapp.app.api.exception;

public class ExternalIntegrationCallException extends RuntimeException {
    private static final String MESSAGE_TEMPLATE = "Error during external integration call: %s";

    public ExternalIntegrationCallException(String message) {
        super(MESSAGE_TEMPLATE.formatted(message));
    }

    public ExternalIntegrationCallException(String message, Throwable cause) {
        super(MESSAGE_TEMPLATE.formatted(message), cause);
    }
}
