package com.skillsift.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;

@Component
public class ProductionConfigValidator {

    private static final Logger log = LoggerFactory.getLogger(ProductionConfigValidator.class);
    private static final Set<String> KNOWN_DEV_SECRETS = Set.of(
            "SkillSiftSecretKeyForJwtAuthenticationMustBeAtLeast256BitsLongAndSecure2026",
            "defaultSecretKeyForSkillSiftApplicationMustBeAtLeast256BitsLong"
    );

    private final Environment env;

    public ProductionConfigValidator(Environment env) {
        this.env = env;
    }

    @PostConstruct
    public void validate() {
        boolean isProdProfile = Arrays.stream(env.getActiveProfiles())
                .anyMatch(p -> "prod".equalsIgnoreCase(p) || "production".equalsIgnoreCase(p));
        String dbUrl = env.getProperty("spring.datasource.url", "");
        boolean isPostgres = dbUrl.toLowerCase().startsWith("jdbc:postgresql:");

        if (!isProdProfile && !isPostgres) {
            return;
        }

        String jwtSecret = env.getProperty("jwt.secret", "");
        if (jwtSecret.isBlank() || KNOWN_DEV_SECRETS.contains(jwtSecret)
                || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "Invalid production JWT_SECRET: must be explicitly set to a unique secret of at least 32 bytes (256 bits).");
        }

        String allowedOrigins = env.getProperty("app.cors.allowed-origins", "");
        if (isProdProfile && (allowedOrigins.isBlank() || "*".equals(allowedOrigins.trim()))) {
            throw new IllegalStateException(
                    "Invalid production FRONTEND_URL / app.cors.allowed-origins: wildcard '*' or empty origins are not permitted in prod.");
        }

        if (env.getProperty("youtube.api.key", "").isBlank()) {
            log.warn("Production startup notice: YOUTUBE_API_KEY is unset; YouTube discovery will return 503.");
        }
        if (env.getProperty("groq.api.key", "").isBlank()) {
            log.warn("Production startup notice: GROQ_API_KEY is unset; AI chat will return 503 and recommendations will use rule-based fallback.");
        }
    }
}
