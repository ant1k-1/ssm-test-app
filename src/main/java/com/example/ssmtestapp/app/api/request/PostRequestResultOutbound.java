package com.example.ssmtestapp.app.api.request;

import com.example.ssmtestapp.domain.request.ResultRq;

public interface PostRequestResultOutbound {
    void execute(ResultRq resultRq);
}
