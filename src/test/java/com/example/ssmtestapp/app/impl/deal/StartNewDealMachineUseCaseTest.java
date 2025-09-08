package com.example.ssmtestapp.app.impl.deal;

import com.example.ssmtestapp.app.api.deal.DealService;
import com.example.ssmtestapp.app.api.deal.exception.UnsupportedDealTypeException;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.repo.Request;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StartNewDealMachineUseCaseTest {
    @Mock
    private RequestRepository requestRepository;
    @Mock
    private DealService stateMachineService;
    @InjectMocks
    private StartNewDealMachineUseCase useCase;

    private Request request;
    private RequestContext requestContext;

    @BeforeEach
    void setUp() {
        request = new Request();
        request.setRqId("rq-1");
        request.setClientId("client-1");
        request.setDealType("creditCard");
        requestContext = new RequestContext(request.getRqId(), request.getClientId(), request.getDealType(), "deal-1");
    }

    @Test
    void execute_shouldSaveRequestAndStartStateMachine_whenDealTypeSupported() {
        when(requestRepository.save(any(Request.class))).thenAnswer(invocation -> invocation.getArgument(0));

        useCase.execute(request, requestContext);

        InOrder inOrder = inOrder(requestRepository, stateMachineService);
        inOrder.verify(requestRepository).save(request);
        inOrder.verify(stateMachineService).startNewMachine(requestContext);
        verifyNoMoreInteractions(requestRepository, stateMachineService);
    }

    @Test
    void execute_shouldThrowUnsupportedDealTypeException_andNotCallSaveOrStart_whenDealTypeUnsupported() {
        request.setDealType("mortgage");
        RequestContext ctx = new RequestContext(request.getRqId(), request.getClientId(), request.getDealType(), "1234");

        assertThatThrownBy(() -> useCase.execute(request, ctx))
            .isInstanceOf(UnsupportedDealTypeException.class)
            .hasMessageContaining("mortgage");

        verifyNoInteractions(requestRepository);
        verifyNoInteractions(stateMachineService);
    }
}
