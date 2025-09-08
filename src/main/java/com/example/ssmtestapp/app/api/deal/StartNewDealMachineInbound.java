package com.example.ssmtestapp.app.api.deal;

import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.repo.Request;

public interface StartNewDealMachineInbound {
    void execute(Request request, RequestContext requestContext);
}
