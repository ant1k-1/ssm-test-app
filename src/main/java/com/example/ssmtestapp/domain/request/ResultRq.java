package com.example.ssmtestapp.domain.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.UUID;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class ResultRq implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private UUID rqId;
    private String clientId;
    private String dealType;
    private String dealStage;
    private RequestStatus rqStatus;
    private RequestResult result;
}
