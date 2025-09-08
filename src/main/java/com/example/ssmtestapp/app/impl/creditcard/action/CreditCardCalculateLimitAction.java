package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import static java.util.Objects.isNull;

@Component
public class CreditCardCalculateLimitAction implements Action<DealState, DealEvent> {

    @Override
    public void execute(StateContext<DealState, DealEvent> ctx) {
        Integer monthlyIncome = ctx.getExtendedState().get(CreditCardVar.MONTHLY_INCOME, Integer.class);
        if (isNull(monthlyIncome)) {
            send(ctx, CommonDealEvent.STOP);
            return;
        }
        double calculatedLimit = Math.floor(monthlyIncome.doubleValue() * 0.35);
        ctx.getExtendedState().getVariables().put(CreditCardVar.CALCULATED_LIMIT, calculatedLimit);
        send(ctx, CreditCardEvent.CALCULATE_DONE);
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private void send(StateContext<DealState, DealEvent> ctx, DealEvent ev) {
        ctx.getStateMachine().sendEvent(Mono.just(MessageBuilder.withPayload(ev).build())).subscribe();
    }
}
