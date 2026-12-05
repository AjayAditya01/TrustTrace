package com.trusttrace.backend.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "trusttrace")
public record TrustTraceProperties(
        MlProperties ml,
        JwtProperties jwt,
        CorsProperties cors,
        MailProperties mail,
        BootstrapAdminProperties bootstrapAdmin
) {
    public record MlProperties(
            String baseUrl,
            int connectTimeoutMs,
            int readTimeoutMs,
            double riskThreshold
    ) {}

    public record JwtProperties(
            String secret,
            long expirationMinutes
    ) {}

    public record CorsProperties(
            List<String> allowedOrigins
    ) {}

    public record MailProperties(
            String from
    ) {}

    public record BootstrapAdminProperties(
            boolean enabled,
            String email,
            String password,
            String fullName
    ) {}
}
