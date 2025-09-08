package com.example.ssmtestapp.adapter.external;

import com.example.ssmtestapp.adapter.external.dto.ClientMonthlyIncomeDto;
import com.example.ssmtestapp.adapter.external.dto.PostResultDto;
import com.example.ssmtestapp.app.api.exception.ExternalIntegrationCallException;
import com.example.ssmtestapp.app.api.request.PostRequestResultOutbound;
import com.example.ssmtestapp.domain.request.ResultRq;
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
public class PostRequestResultAdapter implements PostRequestResultOutbound {
    private final WebClient webClient;
    @Value("${app.integration.external.host.url}")
    private String externalHostApiUrl;
    @Value("${app.integration.external.host.endpoint.postresult.path}")
    private String postResultPath;
    @Value("${app.integration.external.host.endpoint.postresult.timeout}")
    private Integer externalHostPostResultTimeoutSeconds;
    @Value("${app.integration.external.host.endpoint.getdealdata.retries}")
    private Integer externalHostPostResultRetries;

    @Override
    public void execute(ResultRq resultRq) {
        webClient.post()
                .uri(getUri())
            .bodyValue(mapToDto(resultRq))
                .retrieve()
                .bodyToMono(ClientMonthlyIncomeDto.class)
                .timeout(Duration.ofSeconds(externalHostPostResultTimeoutSeconds))
                .retryWhen(Retry.max(externalHostPostResultRetries))
                .onErrorMap(ex -> new ExternalIntegrationCallException("Error getting client solvency from BKI", ex))
                .block();
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private URI getUri() {
        return UriComponentsBuilder
            .fromUriString(externalHostApiUrl)
            .path(postResultPath)
            .build()
            .toUri();
    }

    private PostResultDto mapToDto(ResultRq resultRq) {
        return new PostResultDto(
            resultRq.getRqId().toString(),
            resultRq.getClientId(),
            resultRq.getDealType(),
            resultRq.getDealStage(),
            resultRq.getRqStatus().toString(),
            resultRq.getResult().toString()
        );
    }
}
