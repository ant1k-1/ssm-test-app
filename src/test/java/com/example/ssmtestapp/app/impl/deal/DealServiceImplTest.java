package com.example.ssmtestapp.app.impl.deal;

import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.config.StateMachineFactory;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DealServiceImplTest {
    @Mock
    private StateMachineFactory<DealState, DealEvent> smFactory;
    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private StateMachine<DealState, DealEvent> sm;
    @InjectMocks
    private DealServiceImpl dealService;

    @Test
    void startNewMachine() {
        when(smFactory.getStateMachine(any(UUID.class))).thenReturn(sm);

        dealService.startNewMachine(new RequestContext());
        verify(smFactory, Mockito.times(1)).getStateMachine(any(UUID.class));
    }
}
