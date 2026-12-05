package com.trusttrace.backend.ml;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

public record MlHealthResponse(
        String status,
        Map<String, Boolean> models,
        @JsonProperty("identity_model_version") String identityModelVersion
) {}
