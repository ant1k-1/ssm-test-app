package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.app.api.client.GetClientMonthlyIncomeOutbound;
import com.example.ssmtestapp.app.api.deal.GetRequestedCreditLimitOutbound;
import com.example.ssmtestapp.app.api.request.exception.RequestNotFoundException;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.repo.Request;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.util.function.Tuple2;
import reactor.util.function.Tuples;

import java.util.UUID;

@RequiredArgsConstructor
@Component
public class CreditCardCollectDataAction implements Action<DealState, DealEvent> {
    private final GetClientMonthlyIncomeOutbound clientAdapter;
    private final GetRequestedCreditLimitOutbound dealAdapter;
    private final RequestRepository requestRepository;
    private final ObjectMapper objectMapper;
    private final PlatformTransactionManager txManager;

    @Override
    public void execute(StateContext<DealState, DealEvent> ctx) {
        var requestContext = ctx.getExtendedState().get(CreditCardVar.REQUEST, RequestContext.class);
        if (requestContext == null) {
            send(ctx, CommonDealEvent.STOP);
            return;
        }

        Mono.fromCallable(() -> {
                Integer requested = dealAdapter.execute(UUID.fromString(requestContext.getRqId()), requestContext.getDealId());
                Integer income = clientAdapter.execute(UUID.fromString(requestContext.getRqId()), requestContext.getClientId());
                return Tuples.of(requested, income);
            })
            .subscribeOn(Schedulers.boundedElastic())
            .doOnNext(tuple -> handleSuccess(tuple, ctx, requestContext))
            .doOnError(ex -> handleError(ctx, requestContext))
            .subscribe();
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private void handleSuccess(Tuple2<Integer, Integer> tuple, StateContext<DealState, DealEvent> ctx, RequestContext requestContext) {
        Integer requestedLimit = tuple.getT1();
        Integer monthlyIncome = tuple.getT2();

        ctx.getExtendedState().getVariables().put(CreditCardVar.REQUESTED_LIMIT, requestedLimit);
        ctx.getExtendedState().getVariables().put(CreditCardVar.MONTHLY_INCOME, monthlyIncome);

        TransactionTemplate tx = new TransactionTemplate(txManager);
        tx.execute(status -> {
            Request r = requestRepository.findById(requestContext.getRqId())
                .orElseThrow(() -> new RequestNotFoundException(requestContext.getRqId()));
            r.setDealStage("DEAL_DATA");
            r.setRqStatus(RequestStatus.IN_PROGRESS);
            requestRepository.save(r);
            return null;
        });

        send(ctx, CreditCardEvent.DATA_OK);
    }

    private void handleError(StateContext<DealState, DealEvent> ctx, RequestContext requestContext) {
        TransactionTemplate tx = new TransactionTemplate(txManager);
        tx.execute(status -> {
            Request r = requestRepository.findById(requestContext.getRqId())
                .orElseThrow(() -> new RequestNotFoundException(requestContext.getRqId()));
            r.setRqStatus(RequestStatus.DATA_ERROR);
            try {
                r.setContext(objectMapper.writeValueAsString(ctx.getExtendedState().getVariables()));
            } catch (JsonProcessingException e) {
                r.setContext(ctx.getExtendedState().getVariables().toString());
            }
            requestRepository.save(r);
            return null;
        });
        send(ctx, CommonDealEvent.STOP);
    }

    private void send(StateContext<DealState, DealEvent> ctx, DealEvent ev) {
        ctx.getStateMachine().sendEvent(Mono.just(MessageBuilder.withPayload(ev).build())).subscribe();
    }
}
