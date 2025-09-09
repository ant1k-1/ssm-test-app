package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.CommonDealVar;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.messaging.Message;
import org.springframework.statemachine.ExtendedState;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.StateMachine;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@MockitoSettings(strictness = Strictness.LENIENT)
@ExtendWith(MockitoExtension.class)
class CreditCardCalculateLimitActionTest {
    @Mock
    private StateContext<DealState, DealEvent> context;
    @Mock
    private ExtendedState extendedState;
    @Mock
    private StateMachine<DealState, DealEvent> stateMachine;
    @Captor
    private ArgumentCaptor<Mono<Message<DealEvent>>> eventMonoCaptor;
    @InjectMocks
    private CreditCardCalculateLimitAction action;
    private Map<Object, Object> vars;
    private RequestContext requestContext = new RequestContext().setRqId("123456");

    @BeforeEach
    void setUp() {
        when(context.getExtendedState()).thenReturn(extendedState);
        when(context.getStateMachine()).thenReturn(stateMachine);
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());
        vars = new HashMap<>();
        when(extendedState.getVariables()).thenReturn(vars);
    }

    @Test
    void execute_whenMonthlyIncomeIsNull_sendsStopAndDoesNotPutCalculatedLimit() {
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.get(CreditCardVar.MONTHLY_INCOME, Integer.class)).thenReturn(null);

        action.execute(context);

        await().atMost(2, SECONDS).untilAsserted(() -> {
            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            Message<DealEvent> m = eventMonoCaptor.getValue().block();
            assertThat(m).isNotNull();
            assertThat(m.getPayload()).isEqualTo(CommonDealEvent.STOP);
        });

        assertThat(vars).doesNotContainKey(CreditCardVar.CALCULATED_LIMIT);
    }

    @Test
    void execute_whenMonthlyIncomePresent_calculatesFloorAndSendsCalculateDone() {
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.get(CreditCardVar.MONTHLY_INCOME, Integer.class)).thenReturn(1000);

        action.execute(context);

        await().atMost(2, SECONDS).untilAsserted(() -> {
            assertThat(vars).containsKey(CreditCardVar.CALCULATED_LIMIT);
            Object val = vars.get(CreditCardVar.CALCULATED_LIMIT);
            assertThat(val).isInstanceOf(Double.class);
            assertThat((Double) val).isEqualTo(Math.floor(1000.0 * 0.35));

            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            Message<DealEvent> m = eventMonoCaptor.getValue().block();
            assertThat(m).isNotNull();
            assertThat(m.getPayload()).isEqualTo(CreditCardEvent.CALCULATE_DONE);
        });
    }

    @Test
    void execute_whenMonthlyIncomeDecimalCheck_usesFloorCorrectly() {
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.get(CreditCardVar.MONTHLY_INCOME, Integer.class)).thenReturn(999);

        action.execute(context);

        await().atMost(2, SECONDS).untilAsserted(() -> {
            assertThat(vars).containsKey(CreditCardVar.CALCULATED_LIMIT);
            Double calculated = (Double) vars.get(CreditCardVar.CALCULATED_LIMIT);
            assertThat(calculated).isEqualTo(349.0);

            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            Message<DealEvent> m = eventMonoCaptor.getValue().block();
            assertThat(m.getPayload()).isEqualTo(CreditCardEvent.CALCULATE_DONE);
        });
    }
}
