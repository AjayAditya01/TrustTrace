package com.skillsift.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.*;

class ProductionConfigValidatorTest {

    @Test
    void skipsStrictChecksInDefaultLocalProfileWithH2() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:h2:mem:skillsiftdb")
                .withProperty("jwt.secret", "SkillSiftSecretKeyForJwtAuthenticationMustBeAtLeast256BitsLongAndSecure2026");

        assertDoesNotThrow(() -> new ProductionConfigValidator(env).validate());
    }

    @Test
    void rejectsKnownDevJwtSecretOrShortSecretInProdProfile() {
        MockEnvironment devSecretEnv = new MockEnvironment();
        devSecretEnv.setActiveProfiles("prod");
        devSecretEnv.setProperty("jwt.secret", "SkillSiftSecretKeyForJwtAuthenticationMustBeAtLeast256BitsLongAndSecure2026");
        devSecretEnv.setProperty("app.cors.allowed-origins", "https://trusttrace.vercel.app");

        assertThrows(IllegalStateException.class, () -> new ProductionConfigValidator(devSecretEnv).validate());

        MockEnvironment shortSecretEnv = new MockEnvironment();
        shortSecretEnv.setActiveProfiles("prod");
        shortSecretEnv.setProperty("jwt.secret", "too-short");
        shortSecretEnv.setProperty("app.cors.allowed-origins", "https://trusttrace.vercel.app");

        assertThrows(IllegalStateException.class, () -> new ProductionConfigValidator(shortSecretEnv).validate());
    }

    @Test
    void rejectsWildcardCorsInProdAndAcceptsValidProdConfig() {
        MockEnvironment wildcardCorsEnv = new MockEnvironment();
        wildcardCorsEnv.setActiveProfiles("prod");
        wildcardCorsEnv.setProperty("jwt.secret", "SuperStrongProductionJwtSecretKeyWithOverThirtyTwoBytes2026!");
        wildcardCorsEnv.setProperty("app.cors.allowed-origins", "*");

        assertThrows(IllegalStateException.class, () -> new ProductionConfigValidator(wildcardCorsEnv).validate());

        MockEnvironment validEnv = new MockEnvironment();
        validEnv.setActiveProfiles("prod");
        validEnv.setProperty("jwt.secret", "SuperStrongProductionJwtSecretKeyWithOverThirtyTwoBytes2026!");
        validEnv.setProperty("app.cors.allowed-origins", "https://trusttrace.vercel.app");

        assertDoesNotThrow(() -> new ProductionConfigValidator(validEnv).validate());
    }
}
