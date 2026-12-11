package com.skillsift.controller;

import com.skillsift.dto.AuthResponse;
import com.skillsift.dto.LoginRequest;
import com.skillsift.dto.RegisterRequest;
import com.skillsift.exception.ApiException;
import com.skillsift.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final int MAX_AUTH_ATTEMPTS_PER_MINUTE = 20;
    private static final long WINDOW_MS = 60_000L;
    private static final int MAX_TRACKED_KEYS = 1000;

    private final AuthService authService;
    private final Map<String, Deque<Long>> rateLimitBuckets = new ConcurrentHashMap<>();

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest) {
        enforceAuthRateLimit(clientKey(httpRequest, request.getEmail()));
        AuthResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        enforceAuthRateLimit(clientKey(httpRequest, request.getEmail()));
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    private String clientKey(HttpServletRequest req, String email) {
        String forwarded = req.getHeader("X-Forwarded-For");
        String ip = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].trim()
                : req.getRemoteAddr();
        String normEmail = email != null ? email.trim().toLowerCase(Locale.ROOT) : "";
        return ip + "|" + normEmail;
    }

    private void enforceAuthRateLimit(String key) {
        long now = System.currentTimeMillis();
        if (rateLimitBuckets.size() > MAX_TRACKED_KEYS) {
            rateLimitBuckets.entrySet().removeIf(e -> {
                Deque<Long> q = e.getValue();
                synchronized (q) {
                    return q.isEmpty() || now - q.peekLast() > WINDOW_MS;
                }
            });
        }
        Deque<Long> timestamps = rateLimitBuckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > WINDOW_MS) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= MAX_AUTH_ATTEMPTS_PER_MINUTE) {
                throw new ApiException(429, "Too many authentication attempts. Please wait a minute and try again.");
            }
            timestamps.addLast(now);
        }
    }
}
