package com.example.ssmtestapp.app.impl.deal;

import com.example.ssmtestapp.app.api.deal.DealService;
import com.example.ssmtestapp.app.api.exception.ExternalIntegrationCallException;
import com.example.ssmtestapp.app.api.request.PostRequestResultOutbound;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.creditcard.CreditCardVar;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.ResultRq;
import com.example.ssmtestapp.domain.request.repo.Request;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DealRecoverySchedulerTest {
    @Mock
    private DealService dealService;
    @Mock
    private RequestRepository requestRepository;
    @Mock
    private PostRequestResultOutbound postRequestResultOutbound;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();
    @InjectMocks
    private DealRecoveryScheduler scheduler;

    @Test
    void recover_shouldStartNewMachine_forDataErrorRequests_withRequestContext() throws Exception {
        String rqId = UUID.randomUUID().toString();
        Request req = new Request();
        req.setRqId(rqId);
        req.setRqStatus(RequestStatus.DATA_ERROR);

        RequestContext ctx = new RequestContext(rqId, "client-1", "creditCard", "deal-1");
        String json = objectMapper.writeValueAsString(Map.of(CreditCardVar.REQUEST.toString(), ctx));
        req.setContext(json);
        when(requestRepository.findAllByStatus(List.of(RequestStatus.DATA_ERROR, RequestStatus.RESULT_ERROR)))
            .thenReturn(List.of(req));

        scheduler.recover();

        ArgumentCaptor<RequestContext> captor = ArgumentCaptor.forClass(RequestContext.class);
        verify(dealService, times(1)).startNewMachine(captor.capture());
        RequestContext passed = captor.getValue();

        assertNotNull(passed);
        org.assertj.core.api.Assertions.assertThat(passed.getRqId()).isEqualTo(rqId);
        org.mockito.Mockito.verifyNoMoreInteractions(postRequestResultOutbound);
    }

    @Test
    void recover_shouldNotStartNewMachine_whenRequestContextMissing() {
        String rqId = UUID.randomUUID().toString();
        Request req = new Request();
        req.setRqId(rqId);
        req.setRqStatus(RequestStatus.DATA_ERROR);
        req.setContext("{}");

        when(requestRepository.findAllByStatus(List.of(RequestStatus.DATA_ERROR, RequestStatus.RESULT_ERROR)))
            .thenReturn(List.of(req));

        scheduler.recover();

        verifyNoInteractions(dealService);
    }

    @Test
    void recover_shouldPostResultAndDeleteRequest_forResultErrorRequests() throws Exception {
        String rqId = UUID.randomUUID().toString();
        Request req = new Request();
        req.setRqId(rqId);
        req.setRqStatus(RequestStatus.RESULT_ERROR);
        ResultRq resultRq = new ResultRq(UUID.fromString(rqId), "client-1", "creditCard", "SEND_RESULT", RequestStatus.CALCULATED, null);
        String json = objectMapper.writeValueAsString(Map.of(CreditCardVar.RESULT_RQ.toString(), resultRq));
        req.setContext(json);
        when(requestRepository.findAllByStatus(List.of(RequestStatus.DATA_ERROR, RequestStatus.RESULT_ERROR)))
            .thenReturn(List.of(req));
        doNothing().when(postRequestResultOutbound).execute(any(ResultRq.class));
        doNothing().when(requestRepository).deleteById(rqId);

        scheduler.recover();

        verify(postRequestResultOutbound, times(1)).execute(argThat(arg -> arg.getRqId().toString().equals(rqId)));
        verify(requestRepository, times(1)).deleteById(rqId);
        verifyNoInteractions(dealService);
    }

    @Test
    void recover_shouldNotDelete_whenPostThrowsExternalIntegrationCallException() throws Exception {
        String rqId = UUID.randomUUID().toString();
        Request req = new Request();
        req.setRqId(rqId);
        req.setRqStatus(RequestStatus.RESULT_ERROR);

        ResultRq resultRq = new ResultRq(UUID.fromString(rqId), "client-1", "creditCard", "SEND_RESULT", RequestStatus.CALCULATED, null);
        String json = objectMapper.writeValueAsString(Map.of(CreditCardVar.RESULT_RQ.toString(), resultRq));
        req.setContext(json);

        when(requestRepository.findAllByStatus(List.of(RequestStatus.DATA_ERROR, RequestStatus.RESULT_ERROR)))
            .thenReturn(List.of(req));
        doThrow(new ExternalIntegrationCallException("down")).when(postRequestResultOutbound).execute(any(ResultRq.class));

        scheduler.recover();

        verify(postRequestResultOutbound, times(1)).execute(any(ResultRq.class));
        verify(requestRepository, never()).deleteById(anyString());
    }

    @Test
    void recover_shouldThrowRuntime_whenContextIsInvalidJson() {
        String rqId = UUID.randomUUID().toString();
        Request req = new Request();
        req.setRqId(rqId);
        req.setRqStatus(RequestStatus.DATA_ERROR);
        req.setContext("not-a-json");
        when(requestRepository.findAllByStatus(List.of(RequestStatus.DATA_ERROR, RequestStatus.RESULT_ERROR)))
            .thenReturn(List.of(req));

        assertThrows(RuntimeException.class, () -> scheduler.recover());
    }
}
