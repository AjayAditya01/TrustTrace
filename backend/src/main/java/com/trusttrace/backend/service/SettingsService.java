package com.trusttrace.backend.service;

import com.trusttrace.backend.config.TrustTraceProperties;
import com.trusttrace.backend.dto.SecurityDtos.SecuritySettingsDto;
import com.trusttrace.backend.dto.SecurityDtos.UpdateSecuritySettingsRequest;
import com.trusttrace.backend.entity.DigestFrequency;
import com.trusttrace.backend.entity.UserAccount;
import com.trusttrace.backend.entity.UserSecuritySettings;
import com.trusttrace.backend.exception.ApiException;
import com.trusttrace.backend.ml.MlEngineClient;
import com.trusttrace.backend.ml.MlHealthResponse;
import com.trusttrace.backend.repository.RiskPredictionRepository;
import com.trusttrace.backend.repository.UserAccountRepository;
import com.trusttrace.backend.repository.UserSecuritySettingsRepository;
import com.trusttrace.backend.security.TrustTracePrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettingsService {

    private final UserSecuritySettingsRepository settingsRepository;
    private final UserAccountRepository userAccountRepository;
    private final RiskPredictionRepository predictionRepository;
    private final MlEngineClient mlEngineClient;
    private final TrustTraceProperties properties;

    public SettingsService(
            UserSecuritySettingsRepository settingsRepository,
            UserAccountRepository userAccountRepository,
            RiskPredictionRepository predictionRepository,
            MlEngineClient mlEngineClient,
            TrustTraceProperties properties
    ) {
        this.settingsRepository = settingsRepository;
        this.userAccountRepository = userAccountRepository;
        this.predictionRepository = predictionRepository;
        this.mlEngineClient = mlEngineClient;
        this.properties = properties;
    }

    @Transactional
    public SecuritySettingsDto getSettings(TrustTracePrincipal principal) {
        UserSecuritySettings settings = getOrCreateSettings(principal.id());
        return toDto(settings);
    }

    @Transactional
    public SecuritySettingsDto updateSettings(
            UpdateSecuritySettingsRequest request,
            TrustTracePrincipal principal
    ) {
        UserSecuritySettings settings = getOrCreateSettings(principal.id());
        if (request.emailAlertsEnabled() != null) {
            settings.setEmailAlertsEnabled(request.emailAlertsEnabled());
        }
        if (request.highRiskImmediateAlert() != null) {
            settings.setHighRiskImmediateAlert(request.highRiskImmediateAlert());
        }
        if (request.digestFrequency() != null && !request.digestFrequency().isBlank()) {
            try {
                settings.setDigestFrequency(DigestFrequency.valueOf(request.digestFrequency().trim().toUpperCase()));
            } catch (IllegalArgumentException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DIGEST", "Invalid digest frequency.");
            }
        }
        if (request.sessionTimeoutMinutes() != null && request.sessionTimeoutMinutes() >= 15) {
            settings.setSessionTimeoutMinutes(request.sessionTimeoutMinutes());
        }
        return toDto(settingsRepository.save(settings));
    }

    private UserSecuritySettings getOrCreateSettings(Long userId) {
        return settingsRepository.findByUserAccountId(userId)
                .orElseGet(() -> {
                    UserAccount user = userAccountRepository.findById(userId)
                            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found."));
                    UserSecuritySettings created = new UserSecuritySettings();
                    created.setUserAccount(user);
                    return settingsRepository.save(created);
                });
    }

    private SecuritySettingsDto toDto(UserSecuritySettings settings) {
        String modelVersion = mlEngineClient.checkHealth()
                .map(MlHealthResponse::identityModelVersion)
                .orElse(null);

        Double threshold = (properties != null && properties.ml() != null && properties.ml().riskThreshold() > 0.0)
                ? properties.ml().riskThreshold()
                : predictionRepository.findTop50ByOrderByPredictionTimestampDesc().stream()
                        .findFirst()
                        .map(p -> p.getAccountThreshold())
                        .orElse(0.57);

        return new SecuritySettingsDto(
                settings.isEmailAlertsEnabled(),
                settings.isHighRiskImmediateAlert(),
                settings.getDigestFrequency().name(),
                threshold,
                modelVersion,
                settings.getSessionTimeoutMinutes()
        );
    }
}
