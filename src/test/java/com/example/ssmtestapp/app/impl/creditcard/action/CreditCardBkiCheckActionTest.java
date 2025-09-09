package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.app.api.client.CheckClientSolvencyOutbound;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.CommonDealVar;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestResult;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.ResultRq;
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
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@MockitoSettings(strictness = Strictness.LENIENT)
@ExtendWith(MockitoExtension.class)
class CreditCardBkiCheckActionTest {
    private static final String RQ_ID = UUID.randomUUID().toString();
    private static final String CLIENT_ID = "12345";

    @Mock
    private CheckClientSolvencyOutbound checkClientSolvencyOutbound;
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
    private ArgumentCaptor<Request> requestCaptor;
    @Captor
    private ArgumentCaptor<Mono<Message<DealEvent>>> eventMonoCaptor;
    @InjectMocks
    private CreditCardBkiCheckAction action;

    private RequestContext requestContext;
    private Request request;

    @BeforeEach
    void setUp() {
        when(context.getExtendedState()).thenReturn(extendedState);
        when(context.getStateMachine()).thenReturn(stateMachine);

        requestContext = new RequestContext(RQ_ID, CLIENT_ID, null, null);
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
            DealEvent sentEvent = eventMonoCaptor.getValue().block().getPayload();
            assertThat(sentEvent).isEqualTo(CommonDealEvent.STOP);
        });

        verifyNoInteractions(checkClientSolvencyOutbound, requestRepository);
    }

    @Test
    void execute_whenClientIsTrustworthy_sendsBkiOkEvent() {
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(checkClientSolvencyOutbound.execute(CLIENT_ID)).thenReturn(true);
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());

        action.execute(context);

        await().untilAsserted(() -> {
            verify(checkClientSolvencyOutbound).execute(CLIENT_ID);
            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            DealEvent sentEvent = eventMonoCaptor.getValue().block().getPayload();
            assertThat(sentEvent).isEqualTo(CreditCardEvent.BKI_OK);
        });

        verifyNoInteractions(requestRepository, txManager);
    }

    @Test
    void execute_whenClientIsNotTrustworthy_updatesRequestAndSendsBkiFailEvent() {
        Map<Object, Object> variables = new HashMap<>();
        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.getVariables()).thenReturn(variables);
        when(checkClientSolvencyOutbound.execute(CLIENT_ID)).thenReturn(false);
        when(requestRepository.findById(RQ_ID)).thenReturn(Optional.of(request));
        when(stateMachine.sendEvent(any(Mono.class))).thenReturn(Flux.empty());
        doAnswer(i -> i.getArgument(0))
            .when(requestRepository).save(any());

        action.execute(context);

        await().untilAsserted(() -> {
            verify(checkClientSolvencyOutbound).execute(CLIENT_ID);
            verify(requestRepository).findById(RQ_ID);
            verify(requestRepository).save(requestCaptor.capture());

            Request savedRequest = requestCaptor.getValue();
            assertThat(savedRequest.getRqStatus()).isEqualTo(RequestStatus.CALCULATED);
            assertThat(savedRequest.getResult()).isEqualTo(RequestResult.NO);
            assertThat(variables.get(CommonDealVar.RESULT_RQ)).isNotNull().isInstanceOf(ResultRq.class);

            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            DealEvent sentEvent = eventMonoCaptor.getValue().block().getPayload();
            assertThat(sentEvent).isEqualTo(CreditCardEvent.BKI_FAIL);
        });
    }

    @Test
    void execute_whenBkiCheckFails_updatesRequestToDataErrorAndStopsMachine() {
        Map<Object, Object> variables = new HashMap<>();
        variables.put("someKey", "someValue");

        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.getVariables()).thenReturn(variables);
        when(checkClientSolvencyOutbound.execute(CLIENT_ID)).thenThrow(new RuntimeException("BKI Service Unavailable"));
        when(requestRepository.findById(RQ_ID)).thenReturn(Optional.of(request));
        when(stateMachine.stopReactively()).thenReturn(Mono.empty());

        action.execute(context);

        await().untilAsserted(() -> {
            verify(requestRepository).save(requestCaptor.capture());
            Request savedRequest = requestCaptor.getValue();
            assertThat(savedRequest.getRqStatus()).isEqualTo(RequestStatus.DATA_ERROR);
            assertThat(savedRequest.getContext()).isEqualTo(objectMapper.writeValueAsString(variables));
            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            DealEvent sentEvent = eventMonoCaptor.getValue().block().getPayload();
            assertThat(sentEvent).isEqualTo(CommonDealEvent.STOP);
        });
    }

    @Test
    void execute_whenBkiCheckFailsAndContextSerializationFails_updatesRequestWithToString() throws JsonProcessingException {
        Map<Object, Object> variables = new HashMap<>();
        variables.put("key", "value");

        when(extendedState.get(CommonDealVar.REQUEST, RequestContext.class)).thenReturn(requestContext);
        when(extendedState.getVariables()).thenReturn(variables);
        when(checkClientSolvencyOutbound.execute(CLIENT_ID)).thenThrow(new RuntimeException("BKI Error"));
        when(requestRepository.findById(RQ_ID)).thenReturn(Optional.of(request));
        when(stateMachine.stopReactively()).thenReturn(Mono.empty());
        when(objectMapper.writeValueAsString(any())).thenThrow(new JsonProcessingException("Serialization failed") {});

        action.execute(context);

        await().untilAsserted(() -> {
            verify(requestRepository).save(requestCaptor.capture());
            Request savedRequest = requestCaptor.getValue();
            assertThat(savedRequest.getRqStatus()).isEqualTo(RequestStatus.DATA_ERROR);
            assertThat(savedRequest.getContext()).isEqualTo(variables.toString());
            verify(stateMachine).sendEvent(eventMonoCaptor.capture());
            DealEvent sentEvent = eventMonoCaptor.getValue().block().getPayload();
            assertThat(sentEvent).isEqualTo(CommonDealEvent.STOP);
        });
    }
}