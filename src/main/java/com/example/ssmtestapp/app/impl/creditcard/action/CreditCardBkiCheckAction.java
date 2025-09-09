package com.example.ssmtestapp.app.impl.creditcard.action;

import com.example.ssmtestapp.app.api.client.CheckClientSolvencyOutbound;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.app.impl.deal.action.AbstractDealAction;
import com.example.ssmtestapp.domain.creditcard.CreditCardEvent;
import com.example.ssmtestapp.domain.creditcard.CreditCardState;
import com.example.ssmtestapp.domain.deal.CommonDealVar;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestResult;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.ResultRq;
import com.example.ssmtestapp.domain.request.repo.Request;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import java.util.UUID;

@Component
@Slf4j
public class CreditCardBkiCheckAction extends AbstractDealAction {
    private final CheckClientSolvencyOutbound checkClientSolvencyOutbound;

    public CreditCardBkiCheckAction(PlatformTransactionManager txManager,
        ObjectMapper objectMapper,
        RequestRepository requestRepository,
        CheckClientSolvencyOutbound checkClientSolvencyOutbound) {
        super(txManager, objectMapper, requestRepository);
        this.checkClientSolvencyOutbound = checkClientSolvencyOutbound;
    }

    @Override
    protected void doExecute(StateContext<DealState, DealEvent> context, RequestContext requestContext) throws Exception {
        runBlockingAsync(
            () -> checkClientSolvencyOutbound.execute(requestContext.getClientId()),
            isTrustworthy -> {
                if (Boolean.TRUE.equals(isTrustworthy)) {
                    sendEvent(context, CreditCardEvent.BKI_OK);
                } else {
                    Request updatedRequest = updateRequestTransactional(requestContext.getRqId(), request -> {
                        request.setRqStatus(RequestStatus.CALCULATED);
                        request.setResult(RequestResult.NO);
                    });
                    putToExtendedState(context, CommonDealVar.RESULT_RQ, mapToResultRq(updatedRequest));
                    sendEvent(context, CreditCardEvent.BKI_FAIL);
                }
            },
            ex -> markDataError(context, requestContext)
        );
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private ResultRq mapToResultRq(Request request) {
        return new ResultRq(
            UUID.fromString(request.getRqId()),
            request.getClientId(),
            request.getDealType(),
            CreditCardState.BKI_CHECK.toString(),
            request.getRqStatus(),
            request.getResult()
        );
    }
}
