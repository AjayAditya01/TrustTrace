package com.trusttrace.backend.service;

import com.trusttrace.backend.dto.AuthDtos.AuthSessionResponse;
import com.trusttrace.backend.dto.AuthDtos.LoginRequest;
import com.trusttrace.backend.dto.AuthDtos.MfaVerifyRequest;
import com.trusttrace.backend.dto.AuthDtos.RegisterRequest;
import com.trusttrace.backend.dto.AuthDtos.UserProfileDto;
import com.trusttrace.backend.entity.AccountStatus;
import com.trusttrace.backend.entity.MfaChallenge;
import com.trusttrace.backend.entity.RevokedToken;
import com.trusttrace.backend.entity.Role;
import com.trusttrace.backend.entity.UserAccount;
import com.trusttrace.backend.entity.UserSecuritySettings;
import com.trusttrace.backend.exception.ApiException;
import com.trusttrace.backend.repository.RevokedTokenRepository;
import com.trusttrace.backend.repository.UserAccountRepository;
import com.trusttrace.backend.repository.UserSecuritySettingsRepository;
import com.trusttrace.backend.security.JwtService;
import com.trusttrace.backend.security.TrustTracePrincipal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AuthService {

    static final int DYNAMIC_MFA_FAILURE_THRESHOLD = 3;

    public record LoginClientContext(String ipAddress, String userAgent) {}

    private enum LoginFlowState { AUTHENTICATED, INVALID_PASSWORD, MFA_REQUIRED }

    private record AuthOutcome(
            Long userId,
            Instant previousLoginAt,
            LoginFlowState state,
            AuthSessionResponse session
    ) {
        static AuthOutcome authenticated(Long userId, Instant previousLoginAt, AuthSessionResponse session) {
            return new AuthOutcome(userId, previousLoginAt, LoginFlowState.AUTHENTICATED, session);
        }

        static AuthOutcome invalidPassword(Long userId, Instant previousLoginAt) {
            return new AuthOutcome(userId, previousLoginAt, LoginFlowState.INVALID_PASSWORD, null);
        }

        static AuthOutcome mfaRequired(Long userId, AuthSessionResponse session) {
            return new AuthOutcome(userId, null, LoginFlowState.MFA_REQUIRED, session);
        }
    }

    private final UserAccountRepository userAccountRepository;
    private final UserSecuritySettingsRepository settingsRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final DtoMapperService mapper;
    private final IdentityEventService identityEventService;
    private final MfaChallengeService mfaChallengeService;
    private final TransactionTemplate transactionTemplate;

    public AuthService(
            UserAccountRepository userAccountRepository,
            UserSecuritySettingsRepository settingsRepository,
            RevokedTokenRepository revokedTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            DtoMapperService mapper,
            IdentityEventService identityEventService,
            MfaChallengeService mfaChallengeService,
            PlatformTransactionManager transactionManager
    ) {
        this.userAccountRepository = userAccountRepository;
        this.settingsRepository = settingsRepository;
        this.revokedTokenRepository = revokedTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.mapper = mapper;
        this.identityEventService = identityEventService;
        this.mfaChallengeService = mfaChallengeService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Transactional
    public AuthSessionResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userAccountRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "DUPLICATE_EMAIL",
                    "An account with this email address already exists."
            );
        }

        UserAccount user = new UserAccount();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        user.setOrganization(request.organization() != null ? request.organization().trim() : null);
        user.setStatus(AccountStatus.ACTIVE);
        user.setLastSuccessfulLoginAt(Instant.now().truncatedTo(ChronoUnit.MICROS));

        UserAccount saved = userAccountRepository.save(user);

        UserSecuritySettings settings = new UserSecuritySettings();
        settings.setUserAccount(saved);
        settingsRepository.save(settings);

        var generated = jwtService.generateToken(saved);
        return new AuthSessionResponse(
                generated.token(),
                generated.expiresAt().toString(),
                mapper.toUserDto(saved)
        );
    }

    public AuthSessionResponse login(LoginRequest request) {
        return login(request, null);
    }

    public AuthSessionResponse login(LoginRequest request, LoginClientContext clientContext) {
        Instant loginTimestamp = Instant.now().truncatedTo(ChronoUnit.MICROS);
        AuthOutcome outcome = transactionTemplate.execute(status -> {
            String email = request.email().trim().toLowerCase();
            UserAccount user = userAccountRepository.findByEmailIgnoreCase(email)
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.UNAUTHORIZED,
                            "INVALID_CREDENTIALS",
                            "Invalid email or password."
                    ));

            if (user.getStatus() != AccountStatus.ACTIVE) {
                throw new ApiException(
                        HttpStatus.FORBIDDEN,
                        "ACCOUNT_DISABLED",
                        "This account has been disabled by an administrator."
                );
            }

            if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
                return AuthOutcome.invalidPassword(user.getId(), user.getLastSuccessfulLoginAt());
            }

            int recentFailedAttempts = identityEventService.countRecentFailedLoginAttempts(
                    user.getPublicId(),
                    loginTimestamp
            );
            if (recentFailedAttempts >= DYNAMIC_MFA_FAILURE_THRESHOLD) {
                MfaChallenge challenge = mfaChallengeService.issueChallenge(
                        user,
                        recentFailedAttempts,
                        loginTimestamp
                );
                AuthSessionResponse mfaResponse = AuthSessionResponse.mfaRequired(
                        challenge.getChallengeId(),
                        challenge.getExpiresAt().toString(),
                        recentFailedAttempts,
                        String.format(
                                "Multi-factor verification required after %d consecutive failed login attempts.",
                                recentFailedAttempts
                        )
                );
                return AuthOutcome.mfaRequired(user.getId(), mfaResponse);
            }

            Instant previousLoginAt = user.getLastSuccessfulLoginAt();
            user.setLastSuccessfulLoginAt(loginTimestamp);
            UserAccount saved = userAccountRepository.save(user);

            var generated = jwtService.generateToken(saved);
            AuthSessionResponse session = new AuthSessionResponse(
                    generated.token(),
                    generated.expiresAt().toString(),
                    mapper.toUserDto(saved)
            );
            return AuthOutcome.authenticated(saved.getId(), previousLoginAt, session);
        });

        if (outcome.state() == LoginFlowState.INVALID_PASSWORD) {
            identityEventService.recordFailedLogin(
                    outcome.userId(),
                    loginTimestamp,
                    outcome.previousLoginAt(),
                    clientContext != null ? clientContext.ipAddress() : null,
                    clientContext != null ? clientContext.userAgent() : null,
                    request.deviceId(),
                    request.deviceName(),
                    request.browser(),
                    request.operatingSystem(),
                    request.loginAttemptId()
            );
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "INVALID_CREDENTIALS",
                    "Invalid email or password."
            );
        }

        if (outcome.state() == LoginFlowState.MFA_REQUIRED) {
            return outcome.session();
        }

        identityEventService.recordAuthenticatedLogin(
                outcome.userId(),
                loginTimestamp,
                outcome.previousLoginAt(),
                clientContext != null ? clientContext.ipAddress() : null,
                clientContext != null ? clientContext.userAgent() : null,
                request.deviceId(),
                request.deviceName(),
                request.browser(),
                request.operatingSystem(),
                request.loginAttemptId()
        );

        return outcome.session();
    }

    public AuthSessionResponse verifyMfaChallenge(MfaVerifyRequest request, LoginClientContext clientContext) {
        Instant verifyTimestamp = Instant.now().truncatedTo(ChronoUnit.MICROS);
        var verification = mfaChallengeService.verifyCode(request.challengeId(), request.code(), verifyTimestamp);

        if (!verification.verified()) {
            identityEventService.recordFailedMfaAttempt(
                    verification.userId(),
                    verifyTimestamp,
                    verification.previousLoginAt(),
                    clientContext != null ? clientContext.ipAddress() : null,
                    clientContext != null ? clientContext.userAgent() : null,
                    request.deviceId(),
                    request.deviceName(),
                    request.browser(),
                    request.operatingSystem(),
                    request.loginAttemptId()
            );
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "INVALID_MFA_CODE",
                    "Invalid verification code. Please check the code and try again."
            );
        }

        AuthOutcome outcome = transactionTemplate.execute(status -> {
            UserAccount user = userAccountRepository.findById(verification.userId())
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.UNAUTHORIZED,
                            "USER_NOT_FOUND",
                            "User account no longer exists."
                    ));
            Instant previousLoginAt = user.getLastSuccessfulLoginAt();
            user.setLastSuccessfulLoginAt(verifyTimestamp);
            UserAccount saved = userAccountRepository.save(user);

            var generated = jwtService.generateToken(saved);
            AuthSessionResponse session = new AuthSessionResponse(
                    generated.token(),
                    generated.expiresAt().toString(),
                    mapper.toUserDto(saved)
            );
            return AuthOutcome.authenticated(saved.getId(), previousLoginAt, session);
        });

        identityEventService.recordAuthenticatedLogin(
                outcome.userId(),
                verifyTimestamp,
                outcome.previousLoginAt(),
                clientContext != null ? clientContext.ipAddress() : null,
                clientContext != null ? clientContext.userAgent() : null,
                request.deviceId(),
                request.deviceName(),
                request.browser(),
                request.operatingSystem(),
                request.loginAttemptId()
        );

        return outcome.session();
    }

    @Transactional(readOnly = true)
    public UserProfileDto getCurrentUser(TrustTracePrincipal principal) {
        UserAccount user = userAccountRepository.findById(principal.id())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "USER_NOT_FOUND",
                        "Authenticated user account no longer exists."
                ));
        return mapper.toUserDto(user);
    }

    @Transactional
    public void logout(TrustTracePrincipal principal) {
        if (principal == null || principal.tokenId() == null) {
            return;
        }
        if (!revokedTokenRepository.existsByTokenId(principal.tokenId())) {
            RevokedToken revoked = new RevokedToken();
            revoked.setTokenId(principal.tokenId());
            revoked.setExpiresAt(principal.tokenExpiresAt());
            revokedTokenRepository.save(revoked);
        }
    }

    @Transactional
    public void logoutAll(TrustTracePrincipal principal) {
        UserAccount user = userAccountRepository.findById(principal.id())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "USER_NOT_FOUND",
                        "User account not found."
                ));
        user.setTokensInvalidBefore(Instant.now().plusMillis(1));
        userAccountRepository.save(user);
        logout(principal);
    }
}
