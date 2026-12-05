package com.trusttrace.backend.security;

import com.trusttrace.backend.entity.Role;
import java.time.Instant;

public record TrustTracePrincipal(
        Long id,
        String publicId,
        String email,
        String fullName,
        Role role,
        String tokenId,
        Instant tokenExpiresAt
) {
    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
