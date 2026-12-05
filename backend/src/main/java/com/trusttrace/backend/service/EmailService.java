package com.trusttrace.backend.service;

import com.trusttrace.backend.config.TrustTraceProperties;
import com.trusttrace.backend.exception.ApiException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final DateTimeFormatter EXPIRY_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final TrustTraceProperties properties;
    private final String mailHost;

    public EmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            TrustTraceProperties properties,
            @Value("${spring.mail.host:}") String mailHost
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.properties = properties;
        this.mailHost = mailHost;
    }

    public void sendMfaVerificationCode(
            String recipientEmail,
            String challengeId,
            String code,
            int failedAttemptsSnapshot,
            Instant expiresAt
    ) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        boolean smtpConfigured = mailSender != null && mailHost != null && !mailHost.isBlank();

        if (!smtpConfigured) {
            log.info(
                    "[TrustTrace MFA Dev Fallback] SMTP host is not configured; MFA code for {} (challenge {}): {}",
                    recipientEmail,
                    challengeId,
                    code
            );
            return;
        }

        String fromAddress = (properties.mail() != null
                && properties.mail().from() != null
                && !properties.mail().from().isBlank())
                ? properties.mail().from().trim()
                : "no-reply@trusttrace.local";

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipientEmail);
        message.setSubject("TrustTrace Security Verification Code");
        message.setText(String.format(
                "TrustTrace detected %d consecutive failed sign-in attempts on your account.%n%n"
                        + "Your 6-digit MFA verification code is: %s%n"
                        + "Challenge ID: %s%n"
                        + "Expires at: %s%n%n"
                        + "If you did not attempt to sign in, please reset your password immediately.",
                failedAttemptsSnapshot,
                code,
                challengeId,
                EXPIRY_FMT.format(expiresAt)
        ));

        try {
            mailSender.send(message);
            log.info("Dispatched MFA challenge email {} to {}", challengeId, recipientEmail);
        } catch (MailException ex) {
            log.error("Failed to send MFA email for challenge {} to {}: {}",
                    challengeId, recipientEmail, ex.getMessage());
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "MFA_EMAIL_DELIVERY_FAILED",
                    "Unable to deliver MFA verification email. Please verify SMTP settings or try again."
            );
        }
    }
}
