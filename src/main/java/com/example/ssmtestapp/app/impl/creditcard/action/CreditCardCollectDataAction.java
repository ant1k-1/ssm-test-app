package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.app.api.client.GetClientMonthlyIncomeOutbound;
import com.example.ssmtestapp.app.api.deal.GetRequestedCreditLimitOutbound;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.app.impl.deal.action.AbstractDealAction;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import reactor.util.function.Tuples;

import java.util.UUID;

@Component
public class CreditCardCollectDataAction extends AbstractDealAction {
    private final GetClientMonthlyIncomeOutbound getClientMonthlyIncomeOutbound;
    private final GetRequestedCreditLimitOutbound getRequestedCreditLimitOutbound;

    public CreditCardCollectDataAction(PlatformTransactionManager txManager, ObjectMapper objectMapper, RequestRepository requestRepository,
        GetClientMonthlyIncomeOutbound getClientMonthlyIncomeOutbound, GetRequestedCreditLimitOutbound getRequestedCreditLimitOutbound) {
        super(txManager, objectMapper, requestRepository);
        this.getClientMonthlyIncomeOutbound = getClientMonthlyIncomeOutbound;
        this.getRequestedCreditLimitOutbound = getRequestedCreditLimitOutbound;
    }

    @Override
    protected void doExecute(StateContext<DealState, DealEvent> context, RequestContext requestContext) throws Exception {
        runBlockingAsync(
            () -> {
                Integer requestedLimit = getRequestedCreditLimitOutbound.execute(UUID.fromString(requestContext.getRqId()), requestContext.getDealId());
                Integer monthlyIncome = getClientMonthlyIncomeOutbound.execute(UUID.fromString(requestContext.getRqId()), requestContext.getClientId());
                return Tuples.of(requestedLimit, monthlyIncome);
            },
            tuple -> {
                putToExtendedState(context, CreditCardVar.REQUESTED_LIMIT, tuple.getT1());
                putToExtendedState(context, CreditCardVar.MONTHLY_INCOME, tuple.getT2());
                updateRequestTransactional(requestContext.getRqId(), request -> {
                    request.setDealStage("DEAL_DATA");
                    request.setRqStatus(RequestStatus.IN_PROGRESS);
                });
                sendEvent(context, CreditCardEvent.DATA_OK);
            },
            ex -> {
                updateRequestTransactional(requestContext.getRqId(), request -> {
                    request.setRqStatus(RequestStatus.DATA_ERROR);
                    request.setContext(convertToJsonString(context.getExtendedState().getVariables()));
                });
                stopMachine(context);
            }
        );
    }
}
