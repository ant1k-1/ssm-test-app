package com.example.ssmtestapp.app.api.client;

import java.util.UUID;

public interface GetClientMonthlyIncomeOutbound {
    int execute(UUID rqId, String clientId);
}
