package com.example.ssmtestapp.fw.statemachine;

import com.example.ssmtestapp.app.api.deal.DealStateMachine;
import com.example.ssmtestapp.app.impl.deal.DealStateMachineListener;
import com.example.ssmtestapp.app.impl.deal.action.RoutAction;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.CommonDealState;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.statemachine.config.EnableStateMachineFactory;
import org.springframework.statemachine.config.StateMachineConfigurerAdapter;
import org.springframework.statemachine.config.builders.StateMachineConfigurationConfigurer;
import org.springframework.statemachine.config.builders.StateMachineStateConfigurer;
import org.springframework.statemachine.config.builders.StateMachineTransitionConfigurer;
import org.springframework.statemachine.listener.StateMachineListener;

import java.util.List;

@RequiredArgsConstructor
@Slf4j
@Configuration
@EnableStateMachineFactory
public class StateMachineConfig extends StateMachineConfigurerAdapter<DealState, DealEvent> {
    private final List<DealStateMachine> stateMachineList;
    private final RoutAction routAction;

    @Override
    public void configure(StateMachineConfigurationConfigurer<DealState, DealEvent> config) throws Exception {
        config.withConfiguration()
            .autoStartup(false)
            .listener(listener());
    }

    @Override
    public void configure(StateMachineStateConfigurer<DealState, DealEvent> states) throws Exception {
        log.info("state machine configured");
        states.withStates()
            .initial(CommonDealState.INIT)
            .state(CommonDealState.STARTED, routAction)
            .end(CommonDealState.STOPPED);

        for (DealStateMachine stateMachine : stateMachineList) {
            stateMachine.configure(states);
        }
    }

    @Override
    public void configure(StateMachineTransitionConfigurer<DealState, DealEvent> transitions) throws Exception {
        transitions
            .withExternal()
            .source(CommonDealState.INIT)
            .target(CommonDealState.STARTED)
            .event(CommonDealEvent.START)

            .and()
            .withExternal()
            .source(CommonDealState.STARTED)
            .target(CommonDealState.STOPPED)
            .event(CommonDealEvent.STOP);

        for (DealStateMachine stateMachine : stateMachineList) {
            stateMachine.configure(transitions);
        }
    }

    @Bean
    public StateMachineListener<DealState, DealEvent> listener() {
        return new DealStateMachineListener();
    }
}
