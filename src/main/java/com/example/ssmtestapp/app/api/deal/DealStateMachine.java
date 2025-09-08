package com.example.ssmtestapp.app.api.deal;

import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import org.springframework.statemachine.config.builders.StateMachineStateConfigurer;
import org.springframework.statemachine.config.builders.StateMachineTransitionConfigurer;

public interface DealStateMachine {
    void configure(StateMachineTransitionConfigurer<DealState, DealEvent> transitions) throws Exception;
    void configure(StateMachineStateConfigurer<DealState, DealEvent> states) throws Exception;
}
