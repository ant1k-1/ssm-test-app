package com.example.ssmtestapp.app.impl.deal.action;

import com.example.ssmtestapp.app.api.exception.ExternalIntegrationCallException;
import com.example.ssmtestapp.app.api.request.exception.RequestNotFoundException;
import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.deal.CommonDealEvent;
import com.example.ssmtestapp.domain.deal.CommonDealVar;
import com.example.ssmtestapp.domain.deal.DealEvent;
import com.example.ssmtestapp.domain.deal.DealState;
import com.example.ssmtestapp.domain.deal.DealVar;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.ResultRq;
import com.example.ssmtestapp.domain.request.repo.Request;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import static java.util.Objects.isNull;

@Slf4j
@RequiredArgsConstructor
public abstract class AbstractDealAction implements Action<DealState, DealEvent> {
    protected final PlatformTransactionManager txManager;
    protected final ObjectMapper objectMapper;
    protected final RequestRepository requestRepository;

    @Override
    public final void execute(StateContext<DealState, DealEvent> context) {
        RequestContext requestContext = getRequestContext(context);
        if (isNull(requestContext)) {
            log.error("RequestContext is missing in ExtendedState; send STOP event to SM");
            stopMachine(context);
            return;
        }
        try {
            doExecute(context, requestContext);
        } catch (ExternalIntegrationCallException e) {
            log.warn("External integration failed for rqId={}, marking DATA_ERROR", requestContext.getRqId(), e);
            markDataError(context, requestContext);
            stopMachine(context);
        } catch (RequestNotFoundException e) {
            log.error("Request not found rqId={}, stopping SM", e.getMessage(), e);
            stopMachine(context);
        } catch (Exception e) {
            log.error("Unexpected error in action for rqId={}, stopping SM: {}", requestContext.getRqId(), e.getMessage(), e);
            stopMachine(context);
        }
    }

    protected abstract void doExecute(StateContext<DealState, DealEvent> context, RequestContext requestContext) throws Exception;

    protected <T> void runBlockingAsync(Callable<T> callable, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        Mono.fromCallable(callable)
            .subscribeOn(Schedulers.boundedElastic())
            .doOnNext(onSuccess)
            .doOnError(onError)
            .subscribe();
    }

    protected void deleteRequestTransactional(String rqId) {
        TransactionTemplate tx = new TransactionTemplate(txManager);
        tx.execute(status -> {
            requestRepository.deleteById(rqId);
            return null;
        });
    }

    protected Request updateRequestTransactional(String rqId, Consumer<Request> mutator) {
        TransactionTemplate tx = new TransactionTemplate(txManager);
        return tx.execute(status -> {
            Request r = requestRepository.findById(rqId)
                .orElseThrow(() -> new RequestNotFoundException(rqId));
            mutator.accept(r);
            return requestRepository.save(r);
        });
    }

    protected String convertToJsonString(Object object) {
        try {
            return objectMapper.writeValueAsString(object);
        } catch (JsonProcessingException e) {
            log.warn("Json convert failed", e);
            return object.toString();
        }
    }

    protected ResultRq mapToResultRq(Request request, String dealStage) {
        return new ResultRq(
            UUID.fromString(request.getRqId()),
            request.getClientId(),
            request.getDealType(),
            dealStage,
            request.getRqStatus(),
            request.getResult()
        );
    }

    protected <T> T getFromExtendedState(StateContext<DealState, DealEvent> context, DealVar dealVar, Class<T> clazz) {
        return Objects.requireNonNull(context.getExtendedState().get(dealVar, clazz), "Object from ExtendedState is null");
    }

    protected void putToExtendedState(StateContext<DealState, DealEvent> context, DealVar dealVar, Object object) {
        context.getExtendedState().getVariables().put(dealVar, object);
    }

    protected RequestContext getRequestContext(StateContext<DealState, DealEvent> context) {
        return context.getExtendedState().get(CommonDealVar.REQUEST, RequestContext.class);
    }

    protected void sendEvent(StateContext<DealState, DealEvent> context, DealEvent event) {
        Message<DealEvent> msg = MessageBuilder.withPayload(event).build();
        context.getStateMachine().sendEvent(Mono.just(msg)).subscribe();
    }

    protected void stopMachine(StateContext<DealState, DealEvent> context) {
        sendEvent(context, CommonDealEvent.STOP);
    }

    protected void markDataError(StateContext<DealState, DealEvent> context, RequestContext requestContext) {
        TransactionTemplate transaction = new TransactionTemplate(txManager);
        transaction.execute(status -> {
            Request request = requestRepository.findById(requestContext.getRqId())
                .orElseThrow(() -> new RequestNotFoundException(requestContext.getRqId()));
            request.setRqStatus(RequestStatus.DATA_ERROR);
            request.setContext(convertToJsonString(context.getExtendedState().getVariables()));
            requestRepository.save(request);
            return null;
        });
        sendEvent(context, CommonDealEvent.STOP);
    }
}
