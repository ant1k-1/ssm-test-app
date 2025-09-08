package com.example.ssmtestapp.domain.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@Data
public class RequestContext {
    private String rqId;
    private String clientId;
    private String dealType;
    private String dealId;
}
