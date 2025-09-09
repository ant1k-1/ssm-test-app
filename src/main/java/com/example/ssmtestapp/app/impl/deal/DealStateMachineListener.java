package com.example.ssmtestapp.app.impl.deal;

import com.example.ssmtestapp.app.api.request.exception.RequestNotFoundException;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.listener.StateMachineListenerAdapter;
import org.springframework.statemachine.state.State;
import org.springframework.statemachine.transition.Transition;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Objects;

import static java.util.Objects.nonNull;

@Slf4j
@Component
public class DealStateMachineListener extends StateMachineListenerAdapter<DealState, DealEvent> {
    @Override
    public void stateChanged(State<DealState, DealEvent> from, State<DealState, DealEvent> to) {
        log.info("state changed: from {} to {}", nonNull(from) ? from.getId() : null, to.getId());
    }

    @Override
    public void eventNotAccepted(Message<DealEvent> event) {
        log.info("event not accepted: {}", event.getPayload());
    }

    @Override
    public void stateMachineError(StateMachine<DealState, DealEvent> stateMachine, Exception exception) {
        if (exception instanceof RequestNotFoundException) {
            log.info("state machine critical error: {}", exception.getMessage());
            sendEvent(stateMachine, CommonDealEvent.STOP);
        } else {
            log.info("state machine error: {}", exception.getMessage());
        }
    }

    @Override
    public void transition(Transition<DealState, DealEvent> transition) {
        var source = transition.getSource();
        log.info("transition: from {} to {}", nonNull(source) ? source.getId() : null, transition.getTarget().getId());
    }

    @Override
    public void stateMachineStopped(StateMachine<DealState, DealEvent> stateMachine) {
        log.info("state machine stopped");
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private void sendEvent(StateMachine<DealState, DealEvent> stateMachine, DealEvent ev) {
        stateMachine.sendEvent(Mono.just(MessageBuilder.withPayload(ev).build())).subscribe();
    }
}
