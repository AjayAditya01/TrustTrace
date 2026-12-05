package com.trusttrace.backend.config;

import com.trusttrace.backend.entity.AccountStatus;
import com.trusttrace.backend.entity.Role;
import com.trusttrace.backend.entity.UserAccount;
import com.trusttrace.backend.entity.UserSecuritySettings;
import com.trusttrace.backend.repository.UserAccountRepository;
import com.trusttrace.backend.repository.UserSecuritySettingsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provisions an initial administrator account when bootstrap-admin is enabled in dev configuration.
 * Never seeds fake events, predictions, devices, or alerts.
 */
@Component
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);

    private final TrustTraceProperties properties;
    private final UserAccountRepository userAccountRepository;
    private final UserSecuritySettingsRepository settingsRepository;
    private final PasswordEncoder passwordEncoder;

    public BootstrapAdminRunner(
            TrustTraceProperties properties,
            UserAccountRepository userAccountRepository,
            UserSecuritySettingsRepository settingsRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.properties = properties;
        this.userAccountRepository = userAccountRepository;
        this.settingsRepository = settingsRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        var cfg = properties.bootstrapAdmin();
        if (cfg == null || !cfg.enabled()) {
            return;
        }
        if (userAccountRepository.existsByEmailIgnoreCase(cfg.email())) {
            return;
        }

        UserAccount admin = new UserAccount();
        admin.setFullName(cfg.fullName());
        admin.setEmail(cfg.email().toLowerCase());
        admin.setPasswordHash(passwordEncoder.encode(cfg.password()));
        admin.setRole(Role.ADMIN);
        admin.setOrganization("TrustTrace Security Operations");
        admin.setStatus(AccountStatus.ACTIVE);
        UserAccount saved = userAccountRepository.save(admin);

        UserSecuritySettings settings = new UserSecuritySettings();
        settings.setUserAccount(saved);
        settingsRepository.save(settings);

        log.info("Provisioned bootstrap administrator account ({})", saved.getEmail());
    }
}
