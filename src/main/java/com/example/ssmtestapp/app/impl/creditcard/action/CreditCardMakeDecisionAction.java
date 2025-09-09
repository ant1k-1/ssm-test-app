package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.app.impl.deal.action.AbstractDealAction;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.creditcard.CreditCardState;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.CommonDealVar;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestResult;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.repo.Request;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;

@Component
@Slf4j
public class CreditCardMakeDecisionAction extends AbstractDealAction {
    public CreditCardMakeDecisionAction(PlatformTransactionManager txManager, ObjectMapper objectMapper,
        RequestRepository requestRepository) {
        super(txManager, objectMapper, requestRepository);
    }

    @Override
    protected void doExecute(StateContext<DealState, DealEvent> context, RequestContext requestContext) throws Exception {
        Double calculatedLimit = getFromExtendedState(context, CreditCardVar.CALCULATED_LIMIT, Double.class);
        Integer requestedLimit = getFromExtendedState(context, CreditCardVar.REQUESTED_LIMIT, Integer.class);

        Request updatedRequest = updateRequestTransactional(requestContext.getRqId(), request -> {
            request.setResult(calculatedLimit < requestedLimit.doubleValue() ? RequestResult.NEED_ASSETS : RequestResult.YES);
            request.setRqStatus(RequestStatus.CALCULATED);
        });
        putToExtendedState(context, CommonDealVar.RESULT_RQ, mapToResultRq(updatedRequest, CreditCardState.DECIDE.toString()));
        sendEvent(context, CreditCardEvent.DECIDE_DONE);
    }
}
