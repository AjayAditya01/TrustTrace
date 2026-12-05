package com.trusttrace.backend.ml;

import com.trusttrace.backend.exception.ApiException;
import com.trusttrace.backend.exception.MlServiceUnavailableException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class MlEngineClient {

    private static final Logger log = LoggerFactory.getLogger(MlEngineClient.class);

    private final RestClient mlRestClient;

    public MlEngineClient(RestClient mlRestClient) {
        this.mlRestClient = mlRestClient;
    }

    public Optional<MlHealthResponse> checkHealth() {
        try {
            MlHealthResponse health = mlRestClient.get()
                    .uri("/health")
                    .retrieve()
                    .body(MlHealthResponse.class);
            return Optional.ofNullable(health);
        } catch (RestClientException ex) {
            log.warn("ML engine health check failed: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public MlPredictResponse predictIdentityEvent(MlPredictRequest request, String persistedEventId) {
        try {
            MlPredictResponse response = mlRestClient.post()
                    .uri("/identity/predict-event")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(MlPredictResponse.class);

            validateResponse(response);
            return response;
        } catch (HttpClientErrorException ex) {
            log.warn("ML engine rejected payload for event {} with status {}",
                    persistedEventId, ex.getStatusCode().value());
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "ML_VALIDATION_ERROR",
                    "The Python ML engine rejected the event payload (" + ex.getStatusCode().value() + ")."
            );
        } catch (HttpServerErrorException | ResourceAccessException ex) {
            log.error("ML engine unavailable for event {}: {}", persistedEventId, ex.getMessage());
            throw new MlServiceUnavailableException(
                    "The Python ML scoring service is currently unavailable. The event has been preserved and can be retried safely.",
                    persistedEventId
            );
        } catch (RestClientException ex) {
            log.error("Unexpected ML client error for event {}: {}", persistedEventId, ex.getMessage());
            throw new MlServiceUnavailableException(
                    "Unable to communicate with the Python ML scoring service. The event has been preserved.",
                    persistedEventId
            );
        }
    }

    private void validateResponse(MlPredictResponse r) {
        if (r == null
                || r.eventModelScore() == null
                || r.accountRiskScore() == null
                || r.accountThreshold() == null
                || r.accountThresholdCrossed() == null
                || r.modelVersion() == null
                || r.model() == null) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "ML_INVALID_RESPONSE",
                    "Received an incomplete or malformed prediction response from the ML service."
            );
        }
        if (r.eventModelScore() < 0.0 || r.eventModelScore() > 1.0
                || r.accountRiskScore() < 0.0 || r.accountRiskScore() > 1.0) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "ML_INVALID_RESPONSE",
                    "Received out-of-range score values from the ML service."
            );
        }
    }
}
