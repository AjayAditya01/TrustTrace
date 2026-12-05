package com.trusttrace.backend.exception;

import org.springframework.http.HttpStatus;

public class MlServiceUnavailableException extends ApiException {
    private final String eventId;

    public MlServiceUnavailableException(String message, String eventId) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "ML_SERVICE_UNAVAILABLE", message);
        this.eventId = eventId;
    }

    public String getEventId() {
        return eventId;
    }
}
