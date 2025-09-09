package com.example.ssmtestapp.app.impl.deal;

import com.example.ssmtestapp.app.api.deal.DealService;
import com.example.ssmtestapp.app.api.exception.ExternalIntegrationCallException;
import com.example.ssmtestapp.app.api.request.PostRequestResultOutbound;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.CommonDealVar;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.ResultRq;
import com.example.ssmtestapp.domain.request.repo.Request;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static java.util.Objects.isNull;

@RequiredArgsConstructor
@Component
@Slf4j
public class DealRecoveryScheduler {

    private final DealService dealService;
    private final RequestRepository requestRepository;
    private final ObjectMapper objectMapper;
    private final PostRequestResultOutbound postRequestResultOutbound;

    @Scheduled(
        initialDelayString = "${app.recovery.param.initial-delay}",
        fixedRateString = "${app.recovery.param.fixed-rate}"
    )
    public void recover() {
        log.info("Recovering deals");
        List<Request> requests = requestRepository.findAllByStatus(List.of(RequestStatus.DATA_ERROR, RequestStatus.RESULT_ERROR));
        for (Request request : requests) {
            switch (request.getRqStatus()) {
                case DATA_ERROR -> resolveDataError(request);
                case RESULT_ERROR -> resolveResultError(request);
                default -> {}
            }
        }
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private void resolveDataError(Request request) {
        Map<String, Object> variables = getExtendedStateVars(request.getContext());
        Object reqObj = variables.get(CommonDealVar.REQUEST.toString());
        if (isNull(reqObj)) {
            return;
        }
        RequestContext requestContext = objectMapper.convertValue(reqObj, RequestContext.class);
        log.info("Recovered with context: {}", requestContext);
        dealService.startNewMachine(requestContext);
    }

    private void resolveResultError(Request request) {
        Map<String, Object> variables = getExtendedStateVars(request.getContext());
        Object rqObj = variables.get(CommonDealVar.RESULT_RQ.toString());
        if (isNull(rqObj)) {
            return;
        }
        ResultRq resultRq = objectMapper.convertValue(rqObj, ResultRq.class);

        try {
            postRequestResultOutbound.execute(resultRq);
            requestRepository.deleteById(request.getRqId());
            log.info("Recovered with sending result");
        } catch (ExternalIntegrationCallException ignored) {
            // nothing
        }
    }

    private Map<String, Object> getExtendedStateVars(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }
}
