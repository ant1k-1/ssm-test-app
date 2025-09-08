package com.example.ssmtestapp.adapter.statemachine.creditcard;

import com.example.ssmtestapp.app.api.deal.DealStateMachine;
import com.example.ssmtestapp.app.impl.creditcard.action.*;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.creditcard.CreditCardState;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.CommonDealState;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;
import org.springframework.statemachine.config.builders.StateMachineStateConfigurer;
import org.springframework.statemachine.config.builders.StateMachineTransitionConfigurer;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@RequiredArgsConstructor
@Component
public class CreditCardStateMachineAdapter implements DealStateMachine {
    private final CreditCardBkiCheckAction bkiCheckAction;
    private final CreditCardCollectDataAction collectDataAction;
    private final CreditCardCalculateLimitAction calculateLimitAction;
    private final CreditCardMakeDecisionAction makeDecisionAction;
    private final CreditCardSendResultAction sendResultAction;

    @Override
    public void configure(StateMachineStateConfigurer<DealState, DealEvent> states) throws Exception {
        log.info("Credit card state machine configured");
        states.withStates()
            .state(CreditCardState.BKI_CHECK, bkiCheckAction, null)
            .state(CreditCardState.DEAL_DATA, collectDataAction, null)
            .state(CreditCardState.CALCULATE_LIMIT, calculateLimitAction, null)
            .state(CreditCardState.DECIDE, makeDecisionAction, null)
            .state(CreditCardState.SEND_RESULT, sendResultAction, null);
    }

    @Override
    public void configure(StateMachineTransitionConfigurer<DealState, DealEvent> transitions) throws Exception {
        // STARTED -> BKI_CHECK : product-specific start event
        transitions
            .withExternal()
            .source(CommonDealState.STARTED)
            .target(CreditCardState.BKI_CHECK)
            .event(CreditCardEvent.START_CREDIT_CARD)
            .and()

            // BKI_CHECK -> DEAL_DATA on BKI_OK
            .withExternal()
            .source(CreditCardState.BKI_CHECK)
            .target(CreditCardState.DEAL_DATA)
            .event(CreditCardEvent.BKI_OK)
            .and()

            // BKI_CHECK -> SEND_RESULT on BKI_FAIL
            .withExternal()
            .source(CreditCardState.BKI_CHECK)
            .target(CreditCardState.SEND_RESULT)
            .event(CreditCardEvent.BKI_FAIL)
            .and()

            // DEAL_DATA -> CALCULATE_LIMIT on DATA_OK
            .withExternal()
            .source(CreditCardState.DEAL_DATA)
            .target(CreditCardState.CALCULATE_LIMIT)
            .event(CreditCardEvent.DATA_OK)
            .and()

            // CALCULATE_LIMIT -> DECIDE on CALCULATE_DONE
            .withExternal()
            .source(CreditCardState.CALCULATE_LIMIT)
            .target(CreditCardState.DECIDE)
            .event(CreditCardEvent.CALCULATE_DONE)
            .and()

            // DECIDE -> SEND_RESULT on DECIDE_DONE
            .withExternal()
            .source(CreditCardState.DECIDE)
            .target(CreditCardState.SEND_RESULT)
            .event(CreditCardEvent.DECIDE_DONE)
            .and()

            // SEND_RESULT -> STOPPED on FINISH
            .withExternal()
            .source(CreditCardState.SEND_RESULT)
            .target(CommonDealState.STOPPED)
            .event(CreditCardEvent.FINISH)

            // Остановка SM через детерминированные переходы из каждого состояния:
            .and()
            .withExternal()
            .source(CreditCardState.BKI_CHECK)
            .target(CommonDealState.STOPPED)
            .event(CommonDealEvent.STOP)

            .and()
            .withExternal()
            .source(CreditCardState.DEAL_DATA)
            .target(CommonDealState.STOPPED)
            .event(CommonDealEvent.STOP)

            .and()
            .withExternal()
            .source(CreditCardState.CALCULATE_LIMIT)
            .target(CommonDealState.STOPPED)
            .event(CommonDealEvent.STOP)

            .and()
            .withExternal()
            .source(CreditCardState.DECIDE)
            .target(CommonDealState.STOPPED)
            .event(CommonDealEvent.STOP)

            .and()
            .withExternal()
            .source(CreditCardState.SEND_RESULT)
            .target(CommonDealState.STOPPED)
            .event(CommonDealEvent.STOP);
    }
}
