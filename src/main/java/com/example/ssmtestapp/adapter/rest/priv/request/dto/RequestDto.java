package com.example.ssmtestapp.adapter.rest.priv.request.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class RequestDto {
    @NotBlank(message = "ошибка валидации отсутствует параметр rqId")
    private String rqId;
    @NotBlank(message = "ошибка валидации отсутствует параметр clientId")
    private String clientId;
    @NotBlank(message = "ошибка валидации отсутствует параметр dealType")
    private String dealType;
    @NotBlank(message = "ошибка валидации отсутствует параметр dealId")
    private String dealId;
}
