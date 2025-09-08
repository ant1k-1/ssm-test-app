package com.example.ssmtestapp.adapter.rest.priv.request.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class ResponseDto {
    private String status;
    private String errorCode;
    private String errorDescription;
}
