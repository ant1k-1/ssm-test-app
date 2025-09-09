package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.app.api.client.GetClientMonthlyIncomeOutbound;
import com.example.ssmtestapp.app.api.deal.GetRequestedCreditLimitOutbound;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.CommonDealVar;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.repo.Request;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.statemachine.ExtendedState;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.StateMachine;
import org.springframework.transaction.PlatformTransactionManager;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.awaitility.Awaitility.await;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreditCardCollectDataActionTest {
    private static final String RQ_ID = UUID.randomUUID().toString();
    private static final String CLIENT_ID = "123";
    private static final String DEAL_ID = "456";

    @Mock
    private GetClientMonthlyIncomeOutbound clientAdapter;
    @Mock
    private GetRequestedCreditLimitOutbound dealAdapter;
    @Mock
    private RequestRepository requestRepository;
    @Mock
    private PlatformTransactionManager txManager;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();
    @Mock
    private StateContext<DealState, DealEvent> context;
    @Mock
    private ExtendedState extendedState;
    @Mock
    private StateMachine<DealState, DealEvent> stateMachine;

    @Captor
    private ArgumentCaptor<Mono<Message<DealEvent>>> eventMonoCaptor;

    @InjectMocks
    private CreditCardCollectDataAction action;

    private RequestContext requestContext;
    private Request request;

    @BeforeEach
    void setUp() {
        when(context.getExtendedState()).thenReturn(extendedState);
        when(context.getStateMachine()).thenReturn(stateMachine);

        requestContext = new RequestContext(RQ_ID, CLIENT_ID, "CREDIT", DEAL_ID);
        request = new Request();
        request.setRqId(RQ_ID);
        request.setClientId(CLIENT_ID);
    }

    @Test
    void execute_whenRequestContextIsNull_sendsStopEvent() {
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(null);
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());

        action.execute(context);

        await().untilAsserted(() -> {
            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            DealEvent ev = eventMonoCaptor.getValue().block().getPayload();
            assertThat(ev).isEqualTo(CommonDealEvent.STOP);
        });
    }

    @Test
    void execute_whenSuccess_updatesRequestAndSendsDataOk() {
        Map<Object, Object> vars = new HashMap<>();
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.getVariables()).thenReturn(vars);
        when(dealAdapter.execute(any(), eq(DEAL_ID))).thenReturn(1000);
        when(clientAdapter.execute(any(), eq(CLIENT_ID))).thenReturn(5000);
        when(requestRepository.findById(RQ_ID)).thenReturn(Optional.of(request));
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());

        action.execute(context);

        await().untilAsserted(() -> {
            assertThat(vars).containsEntry(CreditCardVar.REQUESTED_LIMIT, 1000)
                .containsEntry(CreditCardVar.MONTHLY_INCOME, 5000);

            verify(requestRepository).save(argThat(r ->
                r.getRqStatus() == RequestStatus.IN_PROGRESS &&
                    "DEAL_DATA".equals(r.getDealStage())
            ));

            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            DealEvent ev = eventMonoCaptor.getValue().block().getPayload();
            assertThat(ev).isEqualTo(CreditCardEvent.DATA_OK);
        });
    }

    @Test
    void execute_whenError_updatesRequestToDataErrorAndSendsStop() {
        Map<Object, Object> vars = new HashMap<>();
        vars.put("x", "y");
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.getVariables()).thenReturn(vars);
        when(dealAdapter.execute(any(), any())).thenThrow(new RuntimeException("boom"));
        when(requestRepository.findById(RQ_ID)).thenReturn(Optional.of(request));
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());

        action.execute(context);

        await().untilAsserted(() -> {
            verify(requestRepository).save(argThat(r ->
                r.getRqStatus() == RequestStatus.DATA_ERROR &&
                    r.getContext().contains("x")
            ));

            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            DealEvent ev = eventMonoCaptor.getValue().block().getPayload();
            assertThat(ev).isEqualTo(CommonDealEvent.STOP);
        });
    }

    @Test
    void execute_whenErrorAndSerializationFails_fallbacksToToString() throws Exception {
        Map<Object, Object> vars = new HashMap<>();
        vars.put("key", "val");
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.getVariables()).thenReturn(vars);
        when(dealAdapter.execute(any(), any())).thenThrow(new RuntimeException("fail"));
        when(requestRepository.findById(RQ_ID)).thenReturn(Optional.of(request));
        when(objectMapper.writeValueAsString(any())).thenThrow(new JsonProcessingException("boom") {});
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());

        action.execute(context);

        await().untilAsserted(() -> {
            verify(requestRepository).save(argThat(r ->
                r.getRqStatus() == RequestStatus.DATA_ERROR &&
                    r.getContext().equals(vars.toString())
            ));

            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            DealEvent ev = eventMonoCaptor.getValue().block().getPayload();
            assertThat(ev).isEqualTo(CommonDealEvent.STOP);
        });
    }
}