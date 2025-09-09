package com.example.ssmtestapp.app.impl.deal.action;

import com.example.ssmtestapp.app.api.request.exception.RequestNotFoundException;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.CommonDealVar;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.repo.Request;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

import static com.example.ssmtestapp.domain.creditcard.CreditCardEvent.START_CREDIT_CARD;

@Component
public class RoutAction extends AbstractDealAction {
    public RoutAction(PlatformTransactionManager txManager, ObjectMapper objectMapper,
        RequestRepository requestRepository) {
        super(txManager, objectMapper, requestRepository);
    }

    @Override
    protected void doExecute(StateContext<DealState, DealEvent> context, RequestContext requestContext) throws Exception {
        if (requestContext.getDealType().equalsIgnoreCase("creditCard")) {
            updateRequestTransactional(requestContext.getRqId(), request -> {
                request.setRqStatus(RequestStatus.IN_PROGRESS);
                request.setDealStage(START_CREDIT_CARD.toString());
            });
            sendEvent(context, START_CREDIT_CARD);
        } else {
            stopMachine(context);
        }
    }
}
