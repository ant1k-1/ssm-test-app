package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.CommonDealVar;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestResult;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.ResultRq;
import com.example.ssmtestapp.domain.request.repo.Request;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@MockitoSettings(strictness = Strictness.LENIENT)
@ExtendWith(MockitoExtension.class)
class CreditCardMakeDecisionActionTest {
    private static final String RQ_ID = UUID.randomUUID().toString();
    private static final String CLIENT_ID = "client-1";

    @Mock
    private RequestRepository requestRepository;
    @Mock
    private PlatformTransactionManager txManager;
    @Mock
    private StateContext<DealState, DealEvent> context;
    @Mock
    private ExtendedState extendedState;
    @Mock
    private StateMachine<DealState, DealEvent> stateMachine;
    @Captor
    private ArgumentCaptor<Mono<Message<DealEvent>>> eventMonoCaptor;
    @Captor
    private ArgumentCaptor<Request> requestCaptor;
    @InjectMocks
    private CreditCardMakeDecisionAction action;

    private RequestContext requestContext;
    private Request storedRequest;
    private Map<Object, Object> vars;

    @BeforeEach
    void setUp() {
        when(context.getExtendedState()).thenReturn(extendedState);
        when(context.getStateMachine()).thenReturn(stateMachine);
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());
        TransactionStatus txStatus = mock(TransactionStatus.class);
        when(txManager.getTransaction(any())).thenReturn(txStatus);

        requestContext = new RequestContext(RQ_ID, CLIENT_ID, "creditCard", "deal-1");

        storedRequest = new Request();
        storedRequest.setRqId(RQ_ID);
        storedRequest.setClientId(CLIENT_ID);
        storedRequest.setDealType("creditCard");
        storedRequest.setRqStatus(RequestStatus.IN_PROGRESS);

        vars = new HashMap<>();
    }

    @Test
    void execute_whenMissingExtendedState_sendsStopAndDoesNotTouchRepo() {
        when(extendedState.get(CreditCardVar.CALCULATED_LIMIT, Double.class)).thenReturn(null);
        when(extendedState.get(CreditCardVar.REQUESTED_LIMIT, Integer.class)).thenReturn(null);
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(null);

        action.execute(context);

        await().atMost(5, SECONDS).untilAsserted(() -> {
            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            Message<DealEvent> m = eventMonoCaptor.getValue().block();
            assertThat(m).isNotNull();
            assertThat(m.getPayload()).isEqualTo(CommonDealEvent.STOP);
        });

        verifyNoInteractions(requestRepository);
    }

    @Test
    void execute_whenMissingVars_sendsStopAndDoesNotTouchRepo() {
        when(extendedState.get(CreditCardVar.CALCULATED_LIMIT, Double.class)).thenReturn(null);
        when(extendedState.get(CreditCardVar.REQUESTED_LIMIT, Integer.class)).thenReturn(null);
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(new RequestContext());

        action.execute(context);

        await().atMost(5, SECONDS).untilAsserted(() -> {
            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            Message<DealEvent> m = eventMonoCaptor.getValue().block();
            assertThat(m).isNotNull();
            assertThat(m.getPayload()).isEqualTo(CommonDealEvent.STOP);
        });

        verifyNoInteractions(requestRepository);
    }

    @Test
    void execute_whenCalculatedLessThanRequested_setsNeedAssetsAndSendsDecideDone() {
        when(extendedState.get(CreditCardVar.CALCULATED_LIMIT, Double.class)).thenReturn(1000.0);
        when(extendedState.get(CreditCardVar.REQUESTED_LIMIT, Integer.class)).thenReturn(2000);
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.getVariables()).thenReturn(vars);
        when(requestRepository.findById(RQ_ID)).thenReturn(Optional.of(storedRequest));
        doAnswer(i -> i.getArgument(0)).when(requestRepository).save(any());
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());

        action.execute(context);

        await().atMost(5, SECONDS).untilAsserted(() -> {
            verify(requestRepository).save(requestCaptor.capture());
            Request saved = requestCaptor.getValue();
            assertThat(saved.getRqStatus()).isEqualTo(RequestStatus.CALCULATED);
            assertThat(saved.getResult()).isEqualTo(RequestResult.NEED_ASSETS);

            Object rrObj = vars.get(CommonDealVar.RESULT_RQ);
            assertThat(rrObj).isNotNull().isInstanceOf(ResultRq.class);
            ResultRq rr = (ResultRq) rrObj;
            assertThat(rr.getRqId().toString()).hasToString(RQ_ID);
            assertThat(rr.getResult()).isEqualTo(saved.getResult());

            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            Message<DealEvent> m = eventMonoCaptor.getValue().block();
            assertThat(m).isNotNull();
            assertThat(m.getPayload()).isEqualTo(CreditCardEvent.DECIDE_DONE);
        });
    }

    @Test
    void execute_whenCalculatedGreaterOrEqual_setsYesAndSendsDecideDone() {
        when(extendedState.get(CreditCardVar.CALCULATED_LIMIT, Double.class)).thenReturn(3000.0);
        when(extendedState.get(CreditCardVar.REQUESTED_LIMIT, Integer.class)).thenReturn(3000);
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.getVariables()).thenReturn(vars);
        when(requestRepository.findById(RQ_ID)).thenReturn(Optional.of(storedRequest));
        doAnswer(i -> i.getArgument(0)).when(requestRepository).save(any());
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());

        action.execute(context);

        await().atMost(5, SECONDS).untilAsserted(() -> {
            verify(requestRepository).save(requestCaptor.capture());
            Request saved = requestCaptor.getValue();
            assertThat(saved.getRqStatus()).isEqualTo(RequestStatus.CALCULATED);
            assertThat(saved.getResult()).isEqualTo(RequestResult.YES);

            Object rrObj = vars.get(CommonDealVar.RESULT_RQ);
            assertThat(rrObj).isNotNull().isInstanceOf(ResultRq.class);
            ResultRq rr = (ResultRq) rrObj;
            assertThat(rr.getRqId().toString()).hasToString(RQ_ID);
            assertThat(rr.getResult()).isEqualTo(saved.getResult());

            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            Message<DealEvent> m = eventMonoCaptor.getValue().block();
            assertThat(m).isNotNull();
            assertThat(m.getPayload()).isEqualTo(CreditCardEvent.DECIDE_DONE);
        });
    }

    @Test
    void execute_whenRequestNotFound_stopMachine() {
        when(extendedState.get(CreditCardVar.CALCULATED_LIMIT, Double.class)).thenReturn(1000.0);
        when(extendedState.get(CreditCardVar.REQUESTED_LIMIT, Integer.class)).thenReturn(500);
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(requestRepository.findById(RQ_ID)).thenReturn(Optional.empty());
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());

        action.execute(context);

        await().atMost(5, SECONDS).untilAsserted(() -> {
            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            Message<DealEvent> m = eventMonoCaptor.getValue().block();
            assertThat(m.getPayload()).isEqualTo(CommonDealEvent.STOP);
        });
    }
}