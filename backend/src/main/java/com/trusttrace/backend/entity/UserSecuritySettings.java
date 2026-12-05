package com.trusttrace.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "user_security_settings")
public class UserSecuritySettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserAccount userAccount;

    @Column(name = "email_alerts_enabled", nullable = false)
    private boolean emailAlertsEnabled = true;

    @Column(name = "high_risk_immediate_alert", nullable = false)
    private boolean highRiskImmediateAlert = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "digest_frequency", nullable = false, length = 24)
    private DigestFrequency digestFrequency = DigestFrequency.REALTIME;

    @Column(name = "session_timeout_minutes", nullable = false)
    private int sessionTimeoutMinutes = 240;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void onTouch() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public UserAccount getUserAccount() { return userAccount; }
    public void setUserAccount(UserAccount userAccount) { this.userAccount = userAccount; }
    public boolean isEmailAlertsEnabled() { return emailAlertsEnabled; }
    public void setEmailAlertsEnabled(boolean emailAlertsEnabled) { this.emailAlertsEnabled = emailAlertsEnabled; }
    public boolean isHighRiskImmediateAlert() { return highRiskImmediateAlert; }
    public void setHighRiskImmediateAlert(boolean highRiskImmediateAlert) { this.highRiskImmediateAlert = highRiskImmediateAlert; }
    public DigestFrequency getDigestFrequency() { return digestFrequency; }
    public void setDigestFrequency(DigestFrequency digestFrequency) { this.digestFrequency = digestFrequency; }
    public int getSessionTimeoutMinutes() { return sessionTimeoutMinutes; }
    public void setSessionTimeoutMinutes(int sessionTimeoutMinutes) { this.sessionTimeoutMinutes = sessionTimeoutMinutes; }
    public Instant getUpdatedAt() { return updatedAt; }
}
