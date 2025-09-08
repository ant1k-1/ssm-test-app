package com.example.ssmtestapp.app.impl.deal.action;

import com.example.ssmtestapp.app.api.request.exception.RequestNotFoundException;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.CommonDealState;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.ResultRq;
import com.example.ssmtestapp.domain.request.repo.Request;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;
import org.springframework.statemachine.persist.StateMachinePersister;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

import static com.example.ssmtestapp.domain.creditcard.CreditCardEvent.START_CREDIT_CARD;

@Slf4j
@RequiredArgsConstructor
@Component
public class RoutAction implements Action<DealState, DealEvent> {
    private final RequestRepository requestRepository;

    @Transactional
    @Override
    public void execute(StateContext<DealState, DealEvent> context) {
        RequestContext requestContext = context.getExtendedState().get(CreditCardVar.REQUEST, RequestContext.class);
        Request request = requestRepository.findById(requestContext.getRqId())
            .orElseThrow(() -> new RequestNotFoundException(requestContext.getRqId()));
        if (requestContext.getDealType().equalsIgnoreCase("creditcard")) {
            request.setRqStatus(RequestStatus.IN_PROGRESS);
            request.setDealStage(START_CREDIT_CARD.toString());
            sendEvent(context, START_CREDIT_CARD);
        } else {
            sendEvent(context, CommonDealEvent.STOP);
        }
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private void sendEvent(StateContext<DealState, DealEvent> context, DealEvent ev) {
        context.getStateMachine().sendEvent(Mono.just(MessageBuilder.withPayload(ev).build()))
            .subscribe();
    }
}
