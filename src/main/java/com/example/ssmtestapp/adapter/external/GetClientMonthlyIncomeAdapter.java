package com.example.ssmtestapp.adapter.external;

import com.example.ssmtestapp.adapter.external.dto.ClientMonthlyIncomeDto;
import com.example.ssmtestapp.app.api.client.GetClientMonthlyIncomeOutbound;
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
public class GetClientMonthlyIncomeAdapter implements GetClientMonthlyIncomeOutbound {
    private final WebClient webClient;
    @Value("${app.integration.external.host.url}")
    private String externalHostApiUrl;
    @Value("${app.integration.external.host.endpoint.getclientdata.path}")
    private String getGetClientDataPath;
    @Value("${app.integration.external.host.endpoint.getclientdata.timeout}")
    private Integer externalHostGetClientDataTimeoutSeconds;
    @Value("${app.integration.external.host.endpoint.getclientdata.retries}")
    private Integer externalHostGetClientDataRetries;

    @Override
    public int execute(UUID rqId, String clientId) {
        return Optional.ofNullable(webClient.get()
                .uri(getUri(rqId, clientId))
                .retrieve()
                .bodyToMono(ClientMonthlyIncomeDto.class)
                .timeout(Duration.ofSeconds(externalHostGetClientDataTimeoutSeconds))
                .retryWhen(Retry.max(externalHostGetClientDataRetries))
                .onErrorMap(ex -> new ExternalIntegrationCallException("Error getting client solvency from BKI", ex))
                .block())
            .orElseThrow(() -> new ExternalIntegrationCallException("Received empty or invalid response load"))
            .getSum();
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private URI getUri(UUID rqId, String clientId) {
        return UriComponentsBuilder
            .fromUriString(externalHostApiUrl)
            .path(getGetClientDataPath)
            .queryParam("rqId", rqId.toString())
            .queryParam("clientId", clientId)
            .build()
            .toUri();
    }
}
