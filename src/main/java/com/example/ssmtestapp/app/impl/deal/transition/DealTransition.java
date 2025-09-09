package com.example.ssmtestapp.app.impl.deal.transition;

import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.CommonDealState;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.statemachine.config.builders.StateMachineTransitionConfigurer;

@Data
@RequiredArgsConstructor
public class DealTransition {
    protected final DealState source;
    protected final DealState target;
    protected final DealEvent event;

    public void apply(StateMachineTransitionConfigurer<DealState, DealEvent> transitions) throws Exception {
        transitions
            .withExternal()
            .source(source)
            .target(target)
            .event(event)
            .and()

            // сразу детерминированный переход в STOP
            .withExternal()
            .source(source)
            .target(CommonDealState.STOPPED)
            .event(CommonDealEvent.STOP)
            .and();
    }
}
