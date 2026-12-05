package com.trusttrace.backend.service;

import com.trusttrace.backend.entity.AccountStatus;
import com.trusttrace.backend.entity.MfaChallenge;
import com.trusttrace.backend.entity.UserAccount;
import com.trusttrace.backend.exception.ApiException;
import com.trusttrace.backend.repository.MfaChallengeRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MfaChallengeService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int CHALLENGE_TTL_MINUTES = 5;
    private static final int MAX_VERIFICATION_ATTEMPTS = 5;

    private final MfaChallengeRepository challengeRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    public MfaChallengeService(
            MfaChallengeRepository challengeRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService
    ) {
        this.challengeRepository = challengeRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @Transactional
    public MfaChallenge issueChallenge(UserAccount user, int failedAttemptsSnapshot, Instant issuedAt) {
        String code = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        Instant timestamp = (issuedAt != null ? issuedAt : Instant.now()).truncatedTo(ChronoUnit.MICROS);

        MfaChallenge challenge = new MfaChallenge();
        challenge.setUserAccount(user);
        challenge.setCodeHash(passwordEncoder.encode(code));
        challenge.setFailedAttemptsSnapshot(failedAttemptsSnapshot);
        challenge.setVerificationAttempts(0);
        challenge.setConsumed(false);
        challenge.setCreatedAt(timestamp);
        challenge.setExpiresAt(timestamp.plus(CHALLENGE_TTL_MINUTES, ChronoUnit.MINUTES));

        MfaChallenge saved = challengeRepository.save(challenge);
        emailService.sendMfaVerificationCode(
                user.getEmail(),
                saved.getChallengeId(),
                code,
                failedAttemptsSnapshot,
                saved.getExpiresAt()
        );
        return saved;
    }

    /**
     * Validates a challenge submission, recording failed attempts persistently even on rejection.
     *
     * @return authenticated UserAccount when the code is valid, or null when the code is incorrect
     *         (in which case attempts were incremented cleanly so the caller can log telemetry and throw 401).
     */
    @Transactional
    public VerificationResult verifyCode(String challengeId, String rawCode, Instant verifiedAt) {
        MfaChallenge challenge = challengeRepository.findByChallengeId(challengeId.trim())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "INVALID_MFA_CHALLENGE",
                        "Invalid or expired verification challenge. Please sign in again."
                ));

        UserAccount user = challenge.getUserAccount();
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ACCOUNT_DISABLED",
                    "This account has been disabled by an administrator."
            );
        }

        Instant now = (verifiedAt != null ? verifiedAt : Instant.now()).truncatedTo(ChronoUnit.MICROS);
        if (challenge.isConsumed()
                || !challenge.getExpiresAt().isAfter(now)
                || challenge.getVerificationAttempts() >= MAX_VERIFICATION_ATTEMPTS) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "MFA_CHALLENGE_EXPIRED",
                    "Your verification challenge has expired or exceeded maximum attempts. Please sign in again."
            );
        }

        if (!passwordEncoder.matches(rawCode.trim(), challenge.getCodeHash())) {
            challenge.setVerificationAttempts(challenge.getVerificationAttempts() + 1);
            challengeRepository.save(challenge);
            return new VerificationResult(false, user.getId(), user.getLastSuccessfulLoginAt());
        }

        challenge.setConsumed(true);
        challengeRepository.save(challenge);
        return new VerificationResult(true, user.getId(), user.getLastSuccessfulLoginAt());
    }

    public record VerificationResult(boolean verified, Long userId, Instant previousLoginAt) {}
}
