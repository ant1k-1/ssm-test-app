package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.app.api.client.CheckClientSolvencyOutbound;
import com.example.ssmtestapp.app.api.request.exception.RequestNotFoundException;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.creditcard.CreditCardState;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestResult;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.ResultRq;
import com.example.ssmtestapp.domain.request.repo.Request;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.UUID;

@RequiredArgsConstructor
@Component
@Slf4j
public class CreditCardBkiCheckAction implements Action<DealState, DealEvent> {

    private final CheckClientSolvencyOutbound checkClientSolvencyOutbound;
    private final RequestRepository requestRepository;
    private final ObjectMapper objectMapper;
    private final PlatformTransactionManager txManager;

    @Override
    public void execute(StateContext<DealState, DealEvent> ctx) {
        var requestContext = ctx.getExtendedState().get(CreditCardVar.REQUEST, RequestContext.class);
        if (requestContext == null) {
            log.error("RequestContext is null in BKI check");
            sendEvent(ctx, CommonDealEvent.STOP);
            return;
        }

        Mono.fromCallable(() -> checkClientSolvencyOutbound.execute(requestContext.getClientId()))
            .subscribeOn(Schedulers.boundedElastic())
            .doOnNext(isTrustworthy -> {
                if (isTrustworthy) {
                    sendEvent(ctx, CreditCardEvent.BKI_OK);
                } else {
                    TransactionTemplate tx = new TransactionTemplate(txManager);
                    tx.execute(status -> {
                        Request request = requestRepository.findById(requestContext.getRqId())
                            .orElseThrow(() -> new RequestNotFoundException(requestContext.getRqId()));
                        request.setRqStatus(RequestStatus.CALCULATED);
                        request.setResult(RequestResult.NO);
                        requestRepository.save(request);
                        ctx.getExtendedState().getVariables()
                            .put(CreditCardVar.RESULT_RQ, mapToResultRq(request));
                        return null;
                    });

                    sendEvent(ctx, CreditCardEvent.BKI_FAIL);
                }
            })
            .doOnError(ex -> {
                log.error("BKI call failed for rqId={}, setting DATA_ERROR", requestContext.getRqId());
                TransactionTemplate tx = new TransactionTemplate(txManager);
                tx.execute(status -> {
                    Request request = requestRepository.findById(requestContext.getRqId())
                        .orElseThrow(() -> new RequestNotFoundException(requestContext.getRqId()));
                    request.setRqStatus(RequestStatus.DATA_ERROR);
                    try {
                        request.setContext(objectMapper.writeValueAsString(ctx.getExtendedState().getVariables()));
                    } catch (JsonProcessingException e) {
                        request.setContext(ctx.getExtendedState().getVariables().toString());
                    }
                    requestRepository.save(request);
                    return null;
                });
                ctx.getStateMachine().stopReactively().subscribe();
            })
            .subscribe();
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private void sendEvent(StateContext<DealState, DealEvent> ctx, DealEvent ev) {
        ctx.getStateMachine().sendEvent(Mono.just(MessageBuilder.withPayload(ev).build())).subscribe();
    }

    private ResultRq mapToResultRq(Request request) {
        return new ResultRq(
            UUID.fromString(request.getRqId()),
            request.getClientId(),
            request.getDealType(),
            CreditCardState.BKI_CHECK.toString(),
            request.getRqStatus(),
            request.getResult()
        );
    }
}
