package com.example.ssmtestapp.adapter.external.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class PostResultDto {
    private String rqId;
    private String clientId;
    private String dealType;
    private String dealStage;
    private String rqStatus;
    private String result;
}
