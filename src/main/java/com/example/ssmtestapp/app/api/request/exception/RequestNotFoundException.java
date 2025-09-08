package com.example.ssmtestapp.app.api.request.exception;

public class RequestNotFoundException extends RuntimeException {
    private static final String MESSAGE_TEMPLATE = "Request with rqId=%s not found";
    public RequestNotFoundException(String id) {
        super(MESSAGE_TEMPLATE.formatted(id));
    }
}
