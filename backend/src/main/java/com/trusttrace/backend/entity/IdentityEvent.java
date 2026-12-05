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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "identity_events")
public class IdentityEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 80)
    private String eventId;

    @Column(name = "account_id", nullable = false, length = 120)
    private String accountId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private UserAccount userAccount;

    @Column(name = "event_type", nullable = false, length = 40)
    private String eventType;

    @Column(name = "login_successful")
    private Boolean loginSuccessful;

    @Column(name = "event_timestamp", nullable = false)
    private Instant eventTimestamp;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(name = "country", length = 80)
    private String country;

    @Column(name = "location", length = 150)
    private String location;

    @Column(name = "device_id", length = 120)
    private String deviceId;

    @Column(name = "device_name", length = 150)
    private String deviceName;

    @Column(name = "browser", length = 100)
    private String browser;

    @Column(name = "operating_system", length = 100)
    private String operatingSystem;

    @Column(name = "is_new_device", nullable = false)
    private boolean newDevice;

    @Column(name = "is_new_country", nullable = false)
    private boolean newCountry;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts;

    @Column(name = "ip_risk_score", nullable = false)
    private double ipRiskScore;

    @Column(name = "device_trust_score", nullable = false)
    private double deviceTrustScore;

    @Column(name = "geo_velocity_kmh", nullable = false)
    private double geoVelocityKmh;

    @Column(name = "mfa_success", nullable = false)
    private boolean mfaSuccess;

    @Column(name = "mfa_failure", nullable = false)
    private boolean mfaFailure;

    @Column(name = "simulated", nullable = false)
    private boolean simulated;

    @Column(name = "scenario_key", length = 80)
    private String scenarioKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "prediction_status", nullable = false, length = 32)
    private PredictionStatus predictionStatus;

    @Column(name = "prediction_error", length = 500)
    private String predictionError;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (this.eventId == null || this.eventId.isBlank()) {
            this.eventId = "EVT-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        }
        if (this.predictionStatus == null) {
            this.predictionStatus = PredictionStatus.PENDING;
        }
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }
    public UserAccount getUserAccount() { return userAccount; }
    public void setUserAccount(UserAccount userAccount) { this.userAccount = userAccount; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public Boolean getLoginSuccessful() { return loginSuccessful; }
    public void setLoginSuccessful(Boolean loginSuccessful) { this.loginSuccessful = loginSuccessful; }
    public Instant getEventTimestamp() { return eventTimestamp; }
    public void setEventTimestamp(Instant eventTimestamp) { this.eventTimestamp = eventTimestamp; }
    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }
    public String getDeviceName() { return deviceName; }
    public void setDeviceName(String deviceName) { this.deviceName = deviceName; }
    public String getBrowser() { return browser; }
    public void setBrowser(String browser) { this.browser = browser; }
    public String getOperatingSystem() { return operatingSystem; }
    public void setOperatingSystem(String operatingSystem) { this.operatingSystem = operatingSystem; }
    public boolean isNewDevice() { return newDevice; }
    public void setNewDevice(boolean newDevice) { this.newDevice = newDevice; }
    public boolean isNewCountry() { return newCountry; }
    public void setNewCountry(boolean newCountry) { this.newCountry = newCountry; }
    public int getFailedLoginAttempts() { return failedLoginAttempts; }
    public void setFailedLoginAttempts(int failedLoginAttempts) { this.failedLoginAttempts = failedLoginAttempts; }
    public double getIpRiskScore() { return ipRiskScore; }
    public void setIpRiskScore(double ipRiskScore) { this.ipRiskScore = ipRiskScore; }
    public double getDeviceTrustScore() { return deviceTrustScore; }
    public void setDeviceTrustScore(double deviceTrustScore) { this.deviceTrustScore = deviceTrustScore; }
    public double getGeoVelocityKmh() { return geoVelocityKmh; }
    public void setGeoVelocityKmh(double geoVelocityKmh) { this.geoVelocityKmh = geoVelocityKmh; }
    public boolean isMfaSuccess() { return mfaSuccess; }
    public void setMfaSuccess(boolean mfaSuccess) { this.mfaSuccess = mfaSuccess; }
    public boolean isMfaFailure() { return mfaFailure; }
    public void setMfaFailure(boolean mfaFailure) { this.mfaFailure = mfaFailure; }
    public boolean isSimulated() { return simulated; }
    public void setSimulated(boolean simulated) { this.simulated = simulated; }
    public String getScenarioKey() { return scenarioKey; }
    public void setScenarioKey(String scenarioKey) { this.scenarioKey = scenarioKey; }
    public PredictionStatus getPredictionStatus() { return predictionStatus; }
    public void setPredictionStatus(PredictionStatus predictionStatus) { this.predictionStatus = predictionStatus; }
    public String getPredictionError() { return predictionError; }
    public void setPredictionError(String predictionError) { this.predictionError = predictionError; }
    public String getMetadataJson() { return metadataJson; }
    public void setMetadataJson(String metadataJson) { this.metadataJson = metadataJson; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
