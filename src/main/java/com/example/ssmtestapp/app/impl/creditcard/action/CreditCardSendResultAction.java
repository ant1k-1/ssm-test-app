package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.app.api.request.PostRequestResultOutbound;
import com.example.ssmtestapp.app.api.request.exception.RequestNotFoundException;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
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

@RequiredArgsConstructor
@Component
@Slf4j
public class CreditCardSendResultAction implements Action<DealState, DealEvent> {
    private final PostRequestResultOutbound postRequestResultOutbound;
    private final RequestRepository requestRepository;
    private final ObjectMapper objectMapper;
    private final PlatformTransactionManager txManager;

    @Override
    public void execute(StateContext<DealState, DealEvent> ctx) {
        ResultRq rq = ctx.getExtendedState().get(CreditCardVar.RESULT_RQ, ResultRq.class);
        if (rq == null) {
            ctx.getStateMachine().stopReactively().subscribe();
            return;
        }

        Mono.fromCallable(() -> {
                postRequestResultOutbound.execute(rq);
                return true;
            })
            .subscribeOn(Schedulers.boundedElastic())
            .doOnSuccess(v -> {
                TransactionTemplate tx = new TransactionTemplate(txManager);
                tx.execute(status -> {
                    requestRepository.deleteById(rq.getRqId().toString());
                    return null;
                });
                send(ctx, CreditCardEvent.FINISH);
            })
            .doOnError(ex -> {
                TransactionTemplate tx = new TransactionTemplate(txManager);
                tx.execute(status -> {
                    Request request = requestRepository.findById(rq.getRqId().toString())
                        .orElseThrow(() -> new RequestNotFoundException(rq.getRqId().toString()));
                    request.setRqStatus(RequestStatus.RESULT_ERROR);
                    try {
                        request.setContext(objectMapper.writeValueAsString(ctx.getExtendedState().getVariables()));
                    } catch (JsonProcessingException e) {
                        request.setContext(ctx.getExtendedState().getVariables().toString());
                    }
                    requestRepository.save(request);
                    return null;
                });
                send(ctx, CommonDealEvent.STOP);
            })
            .subscribe();
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private void send(StateContext<DealState, DealEvent> ctx, DealEvent ev) {
        ctx.getStateMachine().sendEvent(Mono.just(MessageBuilder.withPayload(ev).build())).subscribe();
    }
}
