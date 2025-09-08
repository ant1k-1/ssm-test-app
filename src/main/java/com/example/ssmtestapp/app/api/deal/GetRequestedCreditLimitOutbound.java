package com.example.ssmtestapp.app.api.deal;

import java.util.UUID;

public interface GetRequestedCreditLimitOutbound {
    int execute(UUID rqId, String dealId);
}
