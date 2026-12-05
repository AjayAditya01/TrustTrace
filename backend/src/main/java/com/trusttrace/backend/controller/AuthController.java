package com.trusttrace.backend.controller;

import com.trusttrace.backend.dto.AuthDtos.AuthSessionResponse;
import com.trusttrace.backend.dto.AuthDtos.LoginRequest;
import com.trusttrace.backend.dto.AuthDtos.MfaVerifyRequest;
import com.trusttrace.backend.dto.AuthDtos.RegisterRequest;
import com.trusttrace.backend.dto.AuthDtos.UserProfileDto;
import com.trusttrace.backend.security.TrustTracePrincipal;
import com.trusttrace.backend.service.AuthService;
import com.trusttrace.backend.service.AuthService.LoginClientContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthSessionResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthSessionResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(authService.login(request, extractClientContext(servletRequest)));
    }

    @PostMapping("/mfa/verify")
    public ResponseEntity<AuthSessionResponse> verifyMfa(
            @Valid @RequestBody MfaVerifyRequest request,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(authService.verifyMfaChallenge(request, extractClientContext(servletRequest)));
    }

    private LoginClientContext extractClientContext(HttpServletRequest request) {
        if (request == null) {
            return new LoginClientContext(null, null);
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        String ipAddress = null;
        if (forwarded != null && !forwarded.isBlank()) {
            ipAddress = forwarded.split(",")[0].trim();
        } else if (request.getRemoteAddr() != null && !request.getRemoteAddr().isBlank()) {
            ipAddress = request.getRemoteAddr().trim();
        }
        String userAgent = request.getHeader("User-Agent");
        return new LoginClientContext(ipAddress, userAgent);
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileDto> me(@AuthenticationPrincipal TrustTracePrincipal principal) {
        return ResponseEntity.ok(authService.getCurrentUser(principal));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal TrustTracePrincipal principal) {
        authService.logout(principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout-all")
    public ResponseEntity<Void> logoutAll(@AuthenticationPrincipal TrustTracePrincipal principal) {
        authService.logoutAll(principal);
        return ResponseEntity.noContent().build();
    }
}
