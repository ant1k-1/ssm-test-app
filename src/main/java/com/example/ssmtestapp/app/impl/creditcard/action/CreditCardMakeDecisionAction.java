package com.example.ssmtestapp.app.impl.creditcard.action;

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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Mono;

import java.util.UUID;

import static java.util.Objects.isNull;

@RequiredArgsConstructor
@Component
@Slf4j
public class CreditCardMakeDecisionAction implements Action<DealState, DealEvent> {
    private final RequestRepository requestRepository;
    private final PlatformTransactionManager txManager;

    @Override
    public void execute(StateContext<DealState, DealEvent> ctx) {
        Double calculatedLimit = ctx.getExtendedState().get(CreditCardVar.CALCULATED_LIMIT, Double.class);
        Integer requestedLimit = ctx.getExtendedState().get(CreditCardVar.REQUESTED_LIMIT, Integer.class);
        var requestContext = ctx.getExtendedState().get(CreditCardVar.REQUEST, RequestContext.class);

        if (isNull(calculatedLimit) || isNull(requestedLimit) || isNull(requestContext)) {
            send(ctx, CommonDealEvent.STOP);
            return;
        }

        TransactionTemplate tx = new TransactionTemplate(txManager);
        Request updated = tx.execute(status -> {
            Request request = requestRepository.findById(requestContext.getRqId())
                .orElseThrow(() -> new RequestNotFoundException(requestContext.getRqId()));

            if (calculatedLimit < requestedLimit.doubleValue()) {
                request.setResult(RequestResult.NEED_ASSETS);
            } else {
                request.setResult(RequestResult.YES);
            }
            request.setRqStatus(RequestStatus.CALCULATED);
            requestRepository.save(request);
            return request;
        });

        ctx.getExtendedState().getVariables().put(CreditCardVar.RESULT_RQ, mapToResultRq(updated));
        send(ctx, CreditCardEvent.DECIDE_DONE);
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private ResultRq mapToResultRq(Request request) {
        return new ResultRq(
            UUID.fromString(request.getRqId()),
            request.getClientId(),
            request.getDealType(),
            CreditCardState.DECIDE.toString(),
            request.getRqStatus(),
            request.getResult()
        );
    }

    private void send(StateContext<DealState, DealEvent> ctx, DealEvent ev) {
        ctx.getStateMachine().sendEvent(Mono.just(MessageBuilder.withPayload(ev).build())).subscribe();
    }
}
