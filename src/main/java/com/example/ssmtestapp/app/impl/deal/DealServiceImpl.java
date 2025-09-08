package com.example.ssmtestapp.app.impl.deal;

import com.example.ssmtestapp.app.api.deal.DealService;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.annotation.Async;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.config.StateMachineFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.UUID;

@RequiredArgsConstructor
@Service
public class DealServiceImpl implements DealService {
    private final StateMachineFactory<DealState, DealEvent> smFactory;

    @Async
    @Override
    public void startNewMachine(RequestContext requestContext) {
        var sm = smFactory.getStateMachine(UUID.randomUUID());
        sm.getExtendedState().getVariables().put(CreditCardVar.REQUEST, requestContext);
        sm.startReactively().subscribe();
        send(sm, CommonDealEvent.START);
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private void send(StateMachine<DealState, DealEvent> sm, DealEvent ev) {
        sm.sendEvent(Mono.just(MessageBuilder.withPayload(ev).build()))
            .subscribe();
    }
}
