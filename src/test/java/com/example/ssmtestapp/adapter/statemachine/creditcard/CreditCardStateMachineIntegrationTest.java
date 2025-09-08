package com.example.ssmtestapp.adapter.statemachine.creditcard;

import com.example.ssmtestapp.adapter.persistence.request.RequestJpaRepository;
import com.example.ssmtestapp.app.api.deal.DealService;
import com.example.ssmtestapp.app.impl.deal.DealRecoveryScheduler;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestResult;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.repo.Request;
import com.example.ssmtestapp.fw.spring.SsmTestAppApplication;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.config.StateMachineFactory;
import org.springframework.statemachine.listener.StateMachineListenerAdapter;
import org.springframework.statemachine.state.State;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.wiremock.spring.ConfigureWireMock;
import org.wiremock.spring.EnableWireMock;
import reactor.core.publisher.Mono;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;

@ActiveProfiles("test")
@EnableWireMock(
    @ConfigureWireMock(port = 8888)
)
@SpringBootTest(classes = SsmTestAppApplication.class)
class CreditCardStateMachineIntegrationTest {
    private static final String RQ_ID = "84e68262-6ab6-44d8-964e-776785d155a9";
    private static final String DEAL_TYPE = "creditCard";

    @Autowired
    private StateMachineFactory<DealState, DealEvent> stateMachineFactory;

    @Autowired
    private RequestJpaRepository requestJpaRepository;

    @MockitoSpyBean
    private DealRecoveryScheduler dealRecoveryScheduler;

    @MockitoBean
    private DealService dealService;

    @BeforeEach
    void cleanup() {
        requestJpaRepository.deleteAll();
        WireMock.reset();
        Mockito.reset(dealRecoveryScheduler, dealService);
    }

    @Test
    void testRoutActionScenario_SmStopped() throws Exception {
        doNothing().when(dealRecoveryScheduler).recover();
        CountDownLatch latch = new CountDownLatch(1);

        startNewStateMachine(latch, "mortgage", true);

        boolean finished = latch.await(15, TimeUnit.SECONDS);
        assertTrue(finished, "State machine did not reach STOPPED in time");
        verify(0, getRequestedFor(urlPathEqualTo("/getClientData")));
        verify(0, getRequestedFor(urlPathEqualTo("/getDealData")));
        verify(0, postRequestedFor(urlPathEqualTo("/postResult")));
        verify(0, getRequestedFor(urlPathMatching("/client/.*?/check-solvency")));
    }

    @Test
    void testSuccessScenario_resultYes() throws Exception {
        stubBki("bki_true_response.json");
        stubGetClientData("client_monthly_income_success_response.json");
        stubGetDealData("requested_limit_success_response.json");
        stubPostResult();
        doNothing().when(dealRecoveryScheduler).recover();
        CountDownLatch latch = new CountDownLatch(1);

         startNewStateMachine(latch, DEAL_TYPE, true);

        boolean finished = latch.await(15, TimeUnit.SECONDS);
        assertTrue(finished, "State machine did not reach STOPPED in time");
        verify(getRequestedFor(urlPathEqualTo("/getClientData")));
        verify(getRequestedFor(urlPathEqualTo("/getDealData")));
        verify(postRequestedFor(urlPathEqualTo("/postResult"))
            .withRequestBody(matchingJsonPath("$.rqId", equalTo(RQ_ID)))
            .withRequestBody(matchingJsonPath("$.rqStatus", equalTo(RequestStatus.CALCULATED.toString())))
            .withRequestBody(matchingJsonPath("$.result", equalTo(RequestResult.YES.toString())))
        );
        verify(getRequestedFor(urlPathMatching("/client/.*?/check-solvency")));
        assertFalse(requestJpaRepository.findById(RQ_ID).isPresent());
    }

    @Test
    void testSuccessScenario_resultNeedAssets_deal() throws Exception {
        stubBki("bki_true_response.json");
        stubGetClientData("client_monthly_income_success_response.json");
        stubGetDealData("requested_limit_fail_response.json");
        stubPostResult();
        doNothing().when(dealRecoveryScheduler).recover();
        CountDownLatch latch = new CountDownLatch(1);

         startNewStateMachine(latch, DEAL_TYPE, true);

        boolean finished = latch.await(15, TimeUnit.SECONDS);  
        assertTrue(finished, "State machine did not reach STOPPED in time");
        verify(getRequestedFor(urlPathEqualTo("/getClientData")));
        verify(getRequestedFor(urlPathEqualTo("/getDealData")));
        verify(postRequestedFor(urlPathEqualTo("/postResult"))
            .withRequestBody(matchingJsonPath("$.rqId", equalTo(RQ_ID)))
            .withRequestBody(matchingJsonPath("$.rqStatus", equalTo(RequestStatus.CALCULATED.toString())))
            .withRequestBody(matchingJsonPath("$.result", equalTo(RequestResult.NEED_ASSETS.toString())))
        );
        verify(getRequestedFor(urlPathMatching("/client/.*?/check-solvency")));
        assertFalse(requestJpaRepository.findById(RQ_ID).isPresent());
    }

    @Test
    void testSuccessScenario_resultNeedAssets_client() throws Exception {
        stubBki("bki_true_response.json");
        stubGetClientData("client_monthly_income_fail_response.json");
        stubGetDealData("requested_limit_success_response.json");
        stubPostResult();
        doNothing().when(dealRecoveryScheduler).recover();
        CountDownLatch latch = new CountDownLatch(1);

         startNewStateMachine(latch, DEAL_TYPE, true);

        boolean finished = latch.await(15, TimeUnit.SECONDS);
        assertTrue(finished, "State machine did not reach STOPPED in time");
        verify(getRequestedFor(urlPathEqualTo("/getClientData")));
        verify(getRequestedFor(urlPathEqualTo("/getDealData")));
        verify(postRequestedFor(urlPathEqualTo("/postResult"))
            .withRequestBody(matchingJsonPath("$.rqId", equalTo(RQ_ID)))
            .withRequestBody(matchingJsonPath("$.rqStatus", equalTo(RequestStatus.CALCULATED.toString())))
            .withRequestBody(matchingJsonPath("$.result", equalTo(RequestResult.NEED_ASSETS.toString())))
        );
        verify(getRequestedFor(urlPathMatching("/client/.*?/check-solvency")));
        assertFalse(requestJpaRepository.findById(RQ_ID).isPresent());
    }

    @Test
    void testBkiFalseScenario_resultNo() throws Exception {
        stubBki("bki_false_response.json");
        stubPostResult();
        doNothing().when(dealRecoveryScheduler).recover();
        CountDownLatch latch = new CountDownLatch(1);
         startNewStateMachine(latch, DEAL_TYPE, true);

        boolean finished = latch.await(15, TimeUnit.SECONDS);  
        assertTrue(finished, "State machine did not reach STOPPED in time");
        verify(0, getRequestedFor(urlPathEqualTo("/getClientData")));
        verify(0, getRequestedFor(urlPathEqualTo("/getDealData")));
        verify(postRequestedFor(urlPathEqualTo("/postResult"))
            .withRequestBody(matchingJsonPath("$.rqId", equalTo(RQ_ID)))
            .withRequestBody(matchingJsonPath("$.rqStatus", equalTo(RequestStatus.CALCULATED.toString())))
            .withRequestBody(matchingJsonPath("$.result", equalTo(RequestResult.NO.toString())))
        );
        verify(getRequestedFor(urlPathMatching("/client/.*?/check-solvency")));
        assertFalse(requestJpaRepository.findById(RQ_ID).isPresent());
    }

    @Test
    void dealDataFailureScenario_statusDataError() throws Exception {
        stubBki("bki_true_response.json");
        stubGetClientData("client_monthly_income_success_response.json");
        stubGetDealDataNotAvailable();
        stubPostResult();
        doNothing().when(dealRecoveryScheduler).recover();
        CountDownLatch latch = new CountDownLatch(1);

         startNewStateMachine(latch, DEAL_TYPE, true);

        boolean finished = latch.await(15, TimeUnit.SECONDS);  
        assertTrue(finished, "State machine did not reach STOPPED in time");
        verify(0, getRequestedFor(urlPathEqualTo("/getClientData")));
        verify(4, getRequestedFor(urlPathEqualTo("/getDealData")));
        verify(0, postRequestedFor(urlPathEqualTo("/postResult")));
        verify(getRequestedFor(urlPathMatching("/client/.*?/check-solvency")));
        assertEquals(RequestStatus.DATA_ERROR, requestJpaRepository.findById(RQ_ID).get().getRqStatus());
    }

    @Test
    void clientDataFailureScenario_statusDataError() throws Exception {
        stubBki("bki_true_response.json");
        stubGetClientDataNotAvailable();
        stubGetDealData("requested_limit_fail_response.json");
        stubPostResult();
        doNothing().when(dealRecoveryScheduler).recover();
        CountDownLatch latch = new CountDownLatch(1);

         startNewStateMachine(latch, DEAL_TYPE, true);

        boolean finished = latch.await(15, TimeUnit.SECONDS);  
        assertTrue(finished, "State machine did not reach STOPPED in time");
        verify(4, getRequestedFor(urlPathEqualTo("/getClientData")));
        verify(1, getRequestedFor(urlPathEqualTo("/getDealData")));
        verify(0, postRequestedFor(urlPathEqualTo("/postResult")));
        verify(getRequestedFor(urlPathMatching("/client/.*?/check-solvency")));
        assertEquals(RequestStatus.DATA_ERROR, requestJpaRepository.findById(RQ_ID).get().getRqStatus());
    }

    @Test
    void testPostResultScenario_resultError() throws Exception {
        stubBki("bki_true_response.json");
        stubGetClientData("client_monthly_income_success_response.json");
        stubGetDealData("requested_limit_success_response.json");
        stubPostResultNotAvailable();
        doNothing().when(dealRecoveryScheduler).recover();
        CountDownLatch latch = new CountDownLatch(1);

         startNewStateMachine(latch, DEAL_TYPE, true);

        boolean finished = latch.await(15, TimeUnit.SECONDS);  
        assertTrue(finished, "State machine did not reach STOPPED in time");
        verify(getRequestedFor(urlPathEqualTo("/getClientData")));
        verify(getRequestedFor(urlPathEqualTo("/getDealData")));
        verify(4, postRequestedFor(urlPathEqualTo("/postResult"))
            .withRequestBody(matchingJsonPath("$.rqId", equalTo(RQ_ID)))
            .withRequestBody(matchingJsonPath("$.rqStatus", equalTo(RequestStatus.CALCULATED.toString())))
            .withRequestBody(matchingJsonPath("$.result", equalTo(RequestResult.YES.toString())))
        );
        verify(getRequestedFor(urlPathMatching("/client/.*?/check-solvency")));
        assertEquals(RequestStatus.RESULT_ERROR, requestJpaRepository.findById(RQ_ID).get().getRqStatus());
    }

    @Test
    void testRecoverScenario_resultError() throws Exception {
        stubBki("bki_true_response.json");
        stubGetClientData("client_monthly_income_success_response.json");
        stubGetDealData("requested_limit_success_response.json");
        stubPostResultForRecover();
        CountDownLatch latch = new CountDownLatch(1);
        doNothing().when(dealRecoveryScheduler).recover();
        
         startNewStateMachine(latch, DEAL_TYPE, true);

        boolean finished = latch.await(20, TimeUnit.SECONDS);
        assertTrue(finished, "State machine did not reach STOPPED in time");
        assertTrue(requestJpaRepository.findById(RQ_ID).isPresent());

        Mockito.reset(dealRecoveryScheduler);
        dealRecoveryScheduler.recover();

        verify(getRequestedFor(urlPathEqualTo("/getClientData")));
        verify(getRequestedFor(urlPathEqualTo("/getDealData")));
        verify(getRequestedFor(urlPathMatching("/client/.*?/check-solvency")));
        verify(5, postRequestedFor(urlPathEqualTo("/postResult"))
            .withRequestBody(matchingJsonPath("$.rqId", equalTo(RQ_ID)))
            .withRequestBody(matchingJsonPath("$.rqStatus", equalTo(RequestStatus.CALCULATED.toString())))
            .withRequestBody(matchingJsonPath("$.result", equalTo(RequestResult.YES.toString())))
        );
        assertFalse(requestJpaRepository.findById(RQ_ID).isPresent());
    }

    @Test
    void testRecoverScenario_dataError() throws Exception {
        stubBki("bki_true_response.json");
        stubGetClientData("client_monthly_income_success_response.json");
        stubGetDealDataForRecover("requested_limit_success_response.json");
        stubPostResult();
        CountDownLatch latch = new CountDownLatch(2);
        doAnswer(invocationOnMock -> {
            startNewStateMachine(latch, DEAL_TYPE, true);
            return null;
        }).when(dealService).startNewMachine(ArgumentMatchers.any(RequestContext.class));

         startNewStateMachine(latch, DEAL_TYPE, true);

        boolean finished = latch.await(20, TimeUnit.SECONDS);  
        assertTrue(finished, "State machine did not reach STOPPED in time");
        verify(1, getRequestedFor(urlPathEqualTo("/getClientData")));
        verify(5, getRequestedFor(urlPathEqualTo("/getDealData")));
        verify(2, getRequestedFor(urlPathMatching("/client/.*?/check-solvency")));
        verify(1, postRequestedFor(urlPathEqualTo("/postResult"))
            .withRequestBody(matchingJsonPath("$.rqId", equalTo(RQ_ID)))
            .withRequestBody(matchingJsonPath("$.rqStatus", equalTo(RequestStatus.CALCULATED.toString())))
            .withRequestBody(matchingJsonPath("$.result", equalTo(RequestResult.YES.toString())))
        );
        assertFalse(requestJpaRepository.findById(RQ_ID).isPresent());
    }


    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private void startNewStateMachine(CountDownLatch latch, String dealType, boolean needSaveToDb) {
        StateMachine<DealState, DealEvent> sm = stateMachineFactory.getStateMachine();
        RequestContext requestContext = new RequestContext(
            RQ_ID,
            "12345",
            dealType,
            "67890"
        );
        if (needSaveToDb) {
            requestJpaRepository.save(new Request(
                requestContext.getRqId(),
                requestContext.getClientId(),
                requestContext.getDealType(),
                requestContext.getDealType(),
                RequestStatus.IN_PROGRESS,
                null,
                null
            ));
        }
        sm.getExtendedState().getVariables().put(CreditCardVar.REQUEST, requestContext);
        sm.addStateListener(new StateMachineListenerAdapter<>() {
            @Override
            public void stateChanged(State<DealState, DealEvent> from, State<DealState, DealEvent> to) {
                if (to != null && "STOPPED".equals(to.getId().toString())) {
                    latch.countDown();
                }
            }
        });
        sm.startReactively().subscribe();
        send(sm, CommonDealEvent.START);
    }

    private void stubBki(String responseFile) throws Exception {
        stubFor(get(urlPathMatching("/client/.*?/check-solvency"))
            .willReturn(okJson(readJson(responseFile))));
    }

    private void stubGetClientData(String responseFile) throws Exception {
        stubFor(get(urlPathEqualTo("/getClientData"))
            .willReturn(okJson(readJson(responseFile))));
    }

    private void stubGetClientDataNotAvailable() throws Exception {
        stubFor(get(urlPathEqualTo("/getClientData"))
            .willReturn(aResponse().withStatus(503)));
    }

    private void stubGetDealData(String responseFile) throws Exception {
        stubFor(get(urlPathEqualTo("/getDealData"))
            .willReturn(okJson(readJson(responseFile))));
    }

    private void stubGetDealDataNotAvailable() throws Exception {
        stubFor(get(urlPathEqualTo("/getDealData"))
            .willReturn(aResponse().withStatus(503)));
    }

    private void stubPostResult() throws Exception {
        stubFor(post(urlPathEqualTo("/postResult"))
            .willReturn(ok()));
    }

    private void stubPostResultNotAvailable() throws Exception {
        stubFor(post(urlPathEqualTo("/postResult"))
            .willReturn(aResponse().withStatus(503)));
    }

    private void stubPostResultForRecover() throws Exception {
        String scenario = "postResult-retries";
        stubFor(post(urlPathEqualTo("/postResult"))
            .inScenario(scenario)
            .whenScenarioStateIs(Scenario.STARTED)
            .willReturn(aResponse().withStatus(503))
            .willSetStateTo("ATTEMPT_2"));

        // 2-я попытка -> 503 -> ATTEMPT_3
        stubFor(post(urlPathEqualTo("/postResult"))
            .inScenario(scenario)
            .whenScenarioStateIs("ATTEMPT_2")
            .willReturn(aResponse().withStatus(503))
            .willSetStateTo("ATTEMPT_3"));

        // 3-я попытка -> 503 -> ATTEMPT_4
        stubFor(post(urlPathEqualTo("/postResult"))
            .inScenario(scenario)
            .whenScenarioStateIs("ATTEMPT_3")
            .willReturn(aResponse().withStatus(503))
            .willSetStateTo("ATTEMPT_4"));

        // 4-я попытка -> 503 -> ATTEMPT_5
        stubFor(post(urlPathEqualTo("/postResult"))
            .inScenario(scenario)
            .whenScenarioStateIs("ATTEMPT_4")
            .willReturn(aResponse().withStatus(503))
            .willSetStateTo("ATTEMPT_5"));

        stubFor(post(urlPathEqualTo("/postResult"))
            .inScenario(scenario)
            .whenScenarioStateIs("ATTEMPT_5")
            .willReturn(ok()));
    }

    private void stubGetDealDataForRecover(String responseFile) throws Exception {
        String scenario = "getDealData-retries";
        stubFor(get(urlPathEqualTo("/getDealData"))
            .inScenario(scenario)
            .whenScenarioStateIs(Scenario.STARTED)
            .willReturn(aResponse().withStatus(503))
            .willSetStateTo("ATTEMPT_2"));

        // 2-я попытка -> 503 -> ATTEMPT_3
        stubFor(get(urlPathEqualTo("/getDealData"))
            .inScenario(scenario)
            .whenScenarioStateIs("ATTEMPT_2")
            .willReturn(aResponse().withStatus(503))
            .willSetStateTo("ATTEMPT_3"));

        // 3-я попытка -> 503 -> ATTEMPT_4
        stubFor(get(urlPathEqualTo("/getDealData"))
            .inScenario(scenario)
            .whenScenarioStateIs("ATTEMPT_3")
            .willReturn(aResponse().withStatus(503))
            .willSetStateTo("ATTEMPT_4"));

        // 4-я попытка -> 503 -> ATTEMPT_5
        stubFor(get(urlPathEqualTo("/getDealData"))
            .inScenario(scenario)
            .whenScenarioStateIs("ATTEMPT_4")
            .willReturn(aResponse().withStatus(503))
            .willSetStateTo("ATTEMPT_5"));

        // 5-я попытка -> 200 + body (успех)
        stubFor(get(urlPathEqualTo("/getDealData"))
            .inScenario(scenario)
            .whenScenarioStateIs("ATTEMPT_5")
            .willReturn(okJson(readJson(responseFile))));
    }

    private String readJson(String filename) throws Exception {
        return Files.readString(Paths.get("src/test/resources/com/example/ssmtestapp/adapter/statemachine/creditcard/" + filename));
    }

    private void send(StateMachine<DealState, DealEvent> sm, DealEvent ev) {
        sm.sendEvent(Mono.just(MessageBuilder.withPayload(ev).build()))
            .subscribe();
    }
}
