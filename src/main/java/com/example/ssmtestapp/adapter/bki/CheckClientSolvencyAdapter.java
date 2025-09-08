package com.example.ssmtestapp.adapter.bki;

import com.example.ssmtestapp.adapter.bki.dto.ClientSolvencyDto;
import com.example.ssmtestapp.app.api.client.CheckClientSolvencyOutbound;
import com.example.ssmtestapp.app.api.exception.ExternalIntegrationCallException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.util.retry.Retry;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

@RequiredArgsConstructor
@Component
public class CheckClientSolvencyAdapter implements CheckClientSolvencyOutbound {
    private final WebClient webClient;
    @Value("${app.integration.external.bki.url}")
    private String bkiApiUrl;
    @Value("${app.integration.external.bki.endpoint.checkClientSolvency.path}")
    private String bkiCheckClientSolvencyPath;
    @Value("${app.integration.external.bki.endpoint.checkClientSolvency.timeout}")
    private Integer bkiTimeoutSeconds;
    @Value("${app.integration.external.bki.endpoint.checkClientSolvency.retries}")
    private Integer bkiRetries;

    @Override
    public Boolean execute(String clientId) {
        return Optional.ofNullable(webClient.get()
                .uri(getUri(clientId))
                .retrieve()
                .bodyToMono(ClientSolvencyDto.class)
                .timeout(Duration.ofSeconds(bkiTimeoutSeconds))
                .retryWhen(Retry.max(bkiRetries))
                .onErrorMap(ex -> new ExternalIntegrationCallException("Error getting client solvency from BKI", ex))
                .block())
            .orElseThrow(() -> new ExternalIntegrationCallException("Received empty or invalid response load"))
            .getSolvency();
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private URI getUri(String clientId) {
        return UriComponentsBuilder
            .fromUriString(bkiApiUrl)
            .path(bkiCheckClientSolvencyPath.formatted(clientId))
            .build()
            .toUri();
    }
}
