package com.example.ssmtestapp.app.impl.deal.action;

import com.example.ssmtestapp.app.api.request.exception.RequestNotFoundException;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.repo.Request;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.statemachine.StateContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import reactor.core.publisher.Mono;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoutActionTest {
    @Mock
    private PlatformTransactionManager txManager;
    @Mock
    private RequestRepository requestRepository;
    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private StateContext<DealState, DealEvent> ctx;
    @InjectMocks
    private RoutAction routAction;
    @Captor
    private ArgumentCaptor<Mono<Message<DealEvent>>> captor;

    @Test
    void execute_success() {
        when(txManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(requestRepository.findById(any())).thenReturn(Optional.of(new Request()));
        when(ctx.getExtendedState().get(any(), any())).thenReturn(new RequestContext().setDealType("creditcard"));

        routAction.execute(ctx);

        verify(requestRepository).findById(any());
        verify(ctx.getStateMachine()).sendEvent(captor.capture());
        Message<DealEvent> actual = captor.getValue().block();
        assertNotNull(actual);
        assertEquals(CreditCardEvent.START_CREDIT_CARD, actual.getPayload());
    }

    @Test
    void execute_notValidDealType() {
        when(ctx.getExtendedState().get(any(), any())).thenReturn(new RequestContext().setDealType("mortgage"));

        routAction.execute(ctx);

        verifyNoInteractions(requestRepository);
        verify(ctx.getStateMachine()).sendEvent(captor.capture());
        Message<DealEvent> actual = captor.getValue().block();
        assertNotNull(actual);
        assertEquals(CommonDealEvent.STOP, actual.getPayload());
    }

    @Test
    void execute_requestNotFoundException() {
        when(txManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(requestRepository.findById(any())).thenReturn(Optional.empty());
        when(ctx.getExtendedState().get(any(), any())).thenReturn(new RequestContext().setDealType("creditcard"));

        routAction.execute(ctx);

        verify(requestRepository).findById(any());
        verify(ctx.getStateMachine()).sendEvent(captor.capture());
        Message<DealEvent> actual = captor.getValue().block();
        assertNotNull(actual);
        assertEquals(CommonDealEvent.STOP, actual.getPayload());
    }
}
