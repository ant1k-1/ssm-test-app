package com.example.ssmtestapp.adapter.rest.priv;

import com.example.ssmtestapp.adapter.rest.priv.request.dto.ResponseDto;
import com.example.ssmtestapp.app.api.deal.exception.UnsupportedDealTypeException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

@RestControllerAdvice
public class PrivateHttpExceptionHandler {
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ResponseDto> handleHttpMessageNotReadableException(HttpMessageNotReadableException ex) {
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(new ResponseDto("ERROR", "400", "ошибка валидации отсутствует тело запроса"));
    }

    @ExceptionHandler({
        MissingRequestHeaderException.class,
        UnsupportedDealTypeException.class
    })
    public ResponseEntity<ResponseDto> handle400(Exception e) {
        return new ResponseEntity<>(new ResponseDto("ERROR", "400", e.getMessage()), HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ResponseDto> handleHandlerMethodValidationException(HandlerMethodValidationException e) {
        String msg = e.getAllErrors().stream()
            .findFirst()
            .map(error -> error.getDefaultMessage())
            .orElse("Validation failure");

        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(new ResponseDto("ERROR", "400", msg));
    }

    @ExceptionHandler({
        ConstraintViolationException.class
    })
    public ResponseEntity<ResponseDto> handleConstraintViolationException(ConstraintViolationException e) {
        String msg = e.getConstraintViolations().stream()
            .findFirst()
            .map(ConstraintViolation::getMessage)
            .orElse("Validation error");

        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(new ResponseDto("ERROR", "400", msg));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ResponseDto> handle500(Exception ex) {
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ResponseDto("ERROR", "500", ex.getMessage()));
    }
}
