package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.app.api.request.PostRequestResultOutbound;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.CommonDealVar;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.ResultRq;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.repo.Request;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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
class CreditCardSendResultActionTest {
    private static final String RQ_ID = UUID.randomUUID().toString();

    @Mock
    private PostRequestResultOutbound postRequestResultOutbound;
    @Mock
    private RequestRepository requestRepository;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();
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
    private CreditCardSendResultAction action;

    private ResultRq resultRq;
    private Map<Object, Object> vars;
    private Request storedRequest;
    private RequestContext requestContext = new RequestContext().setRqId(RQ_ID);

    @BeforeEach
    void setUp() {
        when(context.getExtendedState()).thenReturn(extendedState);
        when(context.getStateMachine()).thenReturn(stateMachine);
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());
        when(stateMachine.stopReactively()).thenReturn(Mono.empty());
        TransactionStatus txStatus = mock(TransactionStatus.class);
        when(txManager.getTransaction(any())).thenReturn(txStatus);

        resultRq = new ResultRq(UUID.fromString(RQ_ID), "client-1", "creditCard", "SEND_RESULT", RequestStatus.CALCULATED, null);
        vars = new HashMap<>();
        storedRequest = new Request();
        storedRequest.setRqId(RQ_ID);
        storedRequest.setClientId("client-1");
        storedRequest.setDealType("creditCard");
        storedRequest.setRqStatus(RequestStatus.CALCULATED);
    }

    @Test
    void execute_whenResultRqIsNull_callsStop() {
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.get(CommonDealVar.RESULT_RQ, ResultRq.class)).thenReturn(null);
        when(stateMachine.stopReactively()).thenReturn(Mono.empty());

        action.execute(context);

        await().atMost(5, SECONDS).untilAsserted(() -> {
            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            DealEvent sentEvent = eventMonoCaptor.getValue().block().getPayload();
            assertThat(sentEvent).isEqualTo(CommonDealEvent.STOP);
        });
        verifyNoInteractions(postRequestResultOutbound, requestRepository);
    }

    @Test
    void execute_whenPostSucceeds_deletesRequestAndSendsFinish() {
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.get(CommonDealVar.RESULT_RQ, ResultRq.class)).thenReturn(resultRq);
        when(extendedState.getVariables()).thenReturn(vars);
        doNothing().when(postRequestResultOutbound).execute(any(ResultRq.class));
        when(requestRepository.findById(RQ_ID)).thenReturn(Optional.of(storedRequest));
        doNothing().when(requestRepository).deleteById(RQ_ID);
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());

        action.execute(context);

        await().atMost(5, SECONDS).untilAsserted(() -> {
            verify(postRequestResultOutbound).execute(resultRq);
            verify(requestRepository).deleteById(RQ_ID);

            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            Message<DealEvent> m = eventMonoCaptor.getValue().block();
            assertThat(m).isNotNull();
            assertThat(m.getPayload()).isEqualTo(CreditCardEvent.FINISH);
        });
    }

    @Test
    void execute_whenPostThrows_marksResultErrorAndSendsStop() throws JsonProcessingException {
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.get(CommonDealVar.RESULT_RQ, ResultRq.class)).thenReturn(resultRq);
        vars.put("k", "v");
        when(extendedState.getVariables()).thenReturn(vars);
        doThrow(new RuntimeException("remote down")).when(postRequestResultOutbound).execute(resultRq);
        when(requestRepository.findById(RQ_ID)).thenReturn(Optional.of(storedRequest));
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"k\":\"v\"}");
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());

        action.execute(context);

        await().atMost(5, SECONDS).untilAsserted(() -> {
            verify(requestRepository).save(requestCaptor.capture());
            Request saved = requestCaptor.getValue();
            assertThat(saved.getRqStatus()).isEqualTo(RequestStatus.RESULT_ERROR);
            assertThat(saved.getContext()).isEqualTo(objectMapper.writeValueAsString(vars));

            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            Message<DealEvent> m = eventMonoCaptor.getValue().block();
            assertThat(m).isNotNull();
            assertThat(m.getPayload()).isEqualTo(CommonDealEvent.STOP);
        });
    }

    @Test
    void execute_whenSerializationFails_savesToStringAndSendsStop() throws JsonProcessingException {
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.get(CommonDealVar.RESULT_RQ, ResultRq.class)).thenReturn(resultRq);
        vars.put("a", 1);
        when(extendedState.getVariables()).thenReturn(vars);
        doThrow(new RuntimeException("remote down")).when(postRequestResultOutbound).execute(resultRq);
        when(requestRepository.findById(RQ_ID)).thenReturn(Optional.of(storedRequest));
        when(objectMapper.writeValueAsString(any())).thenThrow(new JsonProcessingException("boom") {});
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());

        action.execute(context);

        await().atMost(5, SECONDS).untilAsserted(() -> {
            verify(requestRepository).save(requestCaptor.capture());
            Request saved = requestCaptor.getValue();
            assertThat(saved.getRqStatus()).isEqualTo(RequestStatus.RESULT_ERROR);
            assertThat(saved.getContext()).isEqualTo(vars.toString());

            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            Message<DealEvent> m = eventMonoCaptor.getValue().block();
            assertThat(m).isNotNull();
            assertThat(m.getPayload()).isEqualTo(CommonDealEvent.STOP);
        });
    }
}
