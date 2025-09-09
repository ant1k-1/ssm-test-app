package com.example.ssmtestapp.adapter.statemachine.creditcard;

import com.example.ssmtestapp.app.api.deal.DealStateMachine;
import com.example.ssmtestapp.app.impl.creditcard.action.*;
import com.example.ssmtestapp.app.impl.deal.transition.DealTransition;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.config.builders.StateMachineStateConfigurer;
import org.springframework.statemachine.config.builders.StateMachineTransitionConfigurer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

import static com.example.ssmtestapp.domain.creditcard.CreditCardEvent.*;
import static com.example.ssmtestapp.domain.creditcard.CreditCardState.*;
import static com.example.ssmtestapp.domain.deal.CommonDealState.STARTED;
import static com.example.ssmtestapp.domain.deal.CommonDealState.STOPPED;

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
            .state(BKI_CHECK, bkiCheckAction, null)
            .state(DEAL_DATA, collectDataAction, null)
            .state(CALCULATE_LIMIT, calculateLimitAction, null)
            .state(DECIDE, makeDecisionAction, null)
            .state(SEND_RESULT, sendResultAction, null);
    }

    @Override
    public void configure(StateMachineTransitionConfigurer<DealState, DealEvent> transitions) throws Exception {
        for (var transition : getTransitions()) {
            transition.apply(transitions);
        }
    }

    private List<DealTransition> getTransitions() {
        List<DealTransition> transitions = new ArrayList<>();
        transitions.add(new DealTransition(STARTED, BKI_CHECK, START_CREDIT_CARD));
        transitions.add(new DealTransition(BKI_CHECK, DEAL_DATA, BKI_OK));
        transitions.add(new DealTransition(BKI_CHECK, SEND_RESULT, BKI_FAIL));
        transitions.add(new DealTransition(DEAL_DATA, CALCULATE_LIMIT, DATA_OK));
        transitions.add(new DealTransition(CALCULATE_LIMIT, DECIDE, CALCULATE_DONE));
        transitions.add(new DealTransition(DECIDE, SEND_RESULT, DECIDE_DONE));
        transitions.add(new DealTransition(SEND_RESULT, STOPPED, FINISH));
        return transitions;
    }
}
