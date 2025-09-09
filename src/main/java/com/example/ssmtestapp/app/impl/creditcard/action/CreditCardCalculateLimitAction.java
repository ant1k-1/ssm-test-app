package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.app.impl.deal.action.AbstractDealAction;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;

@Component
public class CreditCardCalculateLimitAction extends AbstractDealAction {

    public CreditCardCalculateLimitAction(PlatformTransactionManager txManager,
        ObjectMapper objectMapper, RequestRepository requestRepository) {
        super(txManager, objectMapper, requestRepository);
    }

    @Override
    protected void doExecute(StateContext<DealState, DealEvent> context, RequestContext requestContext) throws Exception {
        Integer monthlyIncome = getFromExtendedState(context, CreditCardVar.MONTHLY_INCOME, Integer.class);
        double calculatedLimit = Math.floor(monthlyIncome.doubleValue() * 0.35);
        putToExtendedState(context, CreditCardVar.CALCULATED_LIMIT, calculatedLimit);
        sendEvent(context, CreditCardEvent.CALCULATE_DONE);
    }
}
