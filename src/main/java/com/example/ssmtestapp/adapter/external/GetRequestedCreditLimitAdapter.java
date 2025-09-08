package com.example.ssmtestapp.adapter.external;

import com.example.ssmtestapp.adapter.external.dto.ClientMonthlyIncomeDto;
import com.example.ssmtestapp.app.api.deal.GetRequestedCreditLimitOutbound;
import com.example.ssmtestapp.app.api.exception.ExternalIntegrationCallException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.util.retry.Retry;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@RequiredArgsConstructor
@Component
public class GetRequestedCreditLimitAdapter implements GetRequestedCreditLimitOutbound {
    private final WebClient webClient;
    @Value("${app.integration.external.host.url}")
    private String externalHostApiUrl;
    @Value("${app.integration.external.host.endpoint.getdealdata.path}")
    private String getGetDealDataPath;
    @Value("${app.integration.external.host.endpoint.getdealdata.timeout}")
    private Integer externalHostGetDealDataTimeoutSeconds;
    @Value("${app.integration.external.host.endpoint.getdealdata.retries}")
    private Integer externalHostGetDealDataRetries;

    @Override
    public int execute(UUID rqId, String dealId) {
        return Optional.ofNullable(webClient.get()
                .uri(getUri(rqId, dealId))
                .retrieve()
                .bodyToMono(ClientMonthlyIncomeDto.class)
                .timeout(Duration.ofSeconds(externalHostGetDealDataTimeoutSeconds))
                .retryWhen(Retry.max(externalHostGetDealDataRetries))
                .onErrorMap(ex -> new ExternalIntegrationCallException("Error getting client solvency from BKI", ex))
                .block())
            .orElseThrow(() -> new ExternalIntegrationCallException("Received empty or invalid response load"))
            .getSum();
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private URI getUri(UUID rqId, String dealId) {
        return UriComponentsBuilder
            .fromUriString(externalHostApiUrl)
            .path(getGetDealDataPath)
            .queryParam("rqId", rqId.toString())
            .queryParam("dealId", dealId)
            .build()
            .toUri();
    }
}
