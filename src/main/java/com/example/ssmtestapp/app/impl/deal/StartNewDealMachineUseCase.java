package com.example.ssmtestapp.app.impl.deal;

import com.example.ssmtestapp.app.api.deal.DealService;
import com.example.ssmtestapp.app.api.deal.StartNewDealMachineInbound;
import com.example.ssmtestapp.app.api.deal.exception.UnsupportedDealTypeException;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.repo.Request;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@RequiredArgsConstructor
@Component
public class StartNewDealMachineUseCase implements StartNewDealMachineInbound {
    private static final Set<String> SUPPORTED_DEAL_TYPES = Set.of("creditCard");

    private final RequestRepository requestRepository;
    private final DealService stateMachineService;

    @Transactional
    @Override
    public void execute(Request request, RequestContext requestContext) {
        validateDealType(request.getDealType());
        requestRepository.save(request);
        stateMachineService.startNewMachine(requestContext);
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private void validateDealType(String dealType) {
        if (!SUPPORTED_DEAL_TYPES.contains(dealType)) {
            throw new UnsupportedDealTypeException(dealType);
        }
    }
}
