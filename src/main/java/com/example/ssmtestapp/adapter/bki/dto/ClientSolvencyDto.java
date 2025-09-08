package com.example.ssmtestapp.adapter.bki.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class ClientSolvencyDto {
    private String clientId;
    private Boolean solvency;
}
