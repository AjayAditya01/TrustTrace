package com.trusttrace.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password,
            String deviceId,
            String deviceName,
            String browser,
            String operatingSystem,
            String loginAttemptId
    ) {
        public LoginRequest(String email, String password) {
            this(email, password, null, null, null, null, null);
        }
    }

    public record RegisterRequest(
            @NotBlank @Size(min = 2, max = 150) String fullName,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @Size(max = 150) String organization
    ) {}

    public record UserProfileDto(
            String id,
            String email,
            String fullName,
            String role,
            String organization,
            String status,
            String lastLoginAt,
            String createdAt
    ) {}

    public record MfaVerifyRequest(
            @NotBlank String challengeId,
            @NotBlank
            @Pattern(regexp = "\\d{6}", message = "Verification code must be a 6-digit numeric code.")
            String code,
            String deviceId,
            String deviceName,
            String browser,
            String operatingSystem,
            String loginAttemptId
    ) {
        public MfaVerifyRequest(String challengeId, String code) {
            this(challengeId, code, null, null, null, null, null);
        }
    }

    public record AuthSessionResponse(
            String status,
            String token,
            String expiresAt,
            UserProfileDto user,
            String challengeId,
            String challengeExpiresAt,
            Integer recentFailedAttempts,
            String message
    ) {
        public AuthSessionResponse(String token, String expiresAt, UserProfileDto user) {
            this("AUTHENTICATED", token, expiresAt, user, null, null, null, null);
        }

        public static AuthSessionResponse mfaRequired(
                String challengeId,
                String challengeExpiresAt,
                int recentFailedAttempts,
                String message
        ) {
            return new AuthSessionResponse(
                    "MFA_REQUIRED",
                    null,
                    null,
                    null,
                    challengeId,
                    challengeExpiresAt,
                    recentFailedAttempts,
                    message
            );
        }
    }

    public record UpdateUserRoleStatusRequest(
            String role,
            String status
    ) {}
}
