package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.app.api.request.PostRequestResultOutbound;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.app.impl.deal.action.AbstractDealAction;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.deal.CommonDealVar;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.ResultRq;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;

@Component
@Slf4j
public class CreditCardSendResultAction extends AbstractDealAction {
    private final PostRequestResultOutbound postRequestResultOutbound;

    public CreditCardSendResultAction(PlatformTransactionManager txManager, ObjectMapper objectMapper, RequestRepository requestRepository,
        PostRequestResultOutbound postRequestResultOutbound) {
        super(txManager, objectMapper, requestRepository);
        this.postRequestResultOutbound = postRequestResultOutbound;
    }

    @Override
    protected void doExecute(StateContext<DealState, DealEvent> context, RequestContext requestContext) throws Exception {
        ResultRq rq = getFromExtendedState(context, CommonDealVar.RESULT_RQ, ResultRq.class);
        runBlockingAsync(
            () -> {
                postRequestResultOutbound.execute(rq);
                return true;
            },
            s -> {
                deleteRequestTransactional(requestContext.getRqId());
                sendEvent(context, CreditCardEvent.FINISH);
            },
            ex -> {
                updateRequestTransactional(requestContext.getRqId(), request -> {
                    request.setRqStatus(RequestStatus.RESULT_ERROR);
                    request.setContext(convertToJsonString(context.getExtendedState().getVariables()));
                });
                stopMachine(context);
            }
        );
    }
}
