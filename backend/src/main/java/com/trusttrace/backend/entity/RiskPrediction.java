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
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "risk_predictions")
public class RiskPrediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "prediction_id", nullable = false, unique = true, length = 80)
    private String predictionId;

    @Column(name = "account_id", nullable = false, length = 120)
    private String accountId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_row_id", nullable = false, unique = true)
    private IdentityEvent event;

    @Column(name = "event_id", nullable = false, unique = true, length = 80)
    private String eventId;

    @Column(name = "event_model_score", nullable = false)
    private double eventModelScore;

    @Column(name = "account_risk_score", nullable = false)
    private double accountRiskScore;

    @Column(name = "account_threshold", nullable = false)
    private double accountThreshold;

    @Column(name = "account_threshold_crossed", nullable = false)
    private boolean accountThresholdCrossed;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 16)
    private RiskLevel riskLevel;

    @Column(name = "model_name", nullable = false, length = 120)
    private String modelName;

    @Column(name = "model_version", nullable = false, length = 40)
    private String modelVersion;

    @Column(name = "prediction_type", nullable = false, length = 64)
    private String predictionType;

    @Column(name = "event_score_interpretation", nullable = false, length = 400)
    private String eventScoreInterpretation;

    @Column(name = "account_assessment_scope", nullable = false, length = 500)
    private String accountAssessmentScope;

    @Column(name = "historical_features_json", nullable = false, columnDefinition = "TEXT")
    private String historicalFeaturesJson;

    @Column(name = "calculated_features_json", nullable = false, columnDefinition = "TEXT")
    private String calculatedFeaturesJson;

    @Column(name = "observed_signals_json", nullable = false, columnDefinition = "TEXT")
    private String observedSignalsJson;

    @Column(name = "message", nullable = false, length = 500)
    private String message;

    @Column(name = "simulated", nullable = false)
    private boolean simulated;

    @Column(name = "prediction_timestamp", nullable = false)
    private Instant predictionTimestamp;

    @PrePersist
    void onCreate() {
        if (this.predictionId == null) {
            this.predictionId = "PRD-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        }
        if (this.predictionTimestamp == null) {
            this.predictionTimestamp = Instant.now();
        }
    }

    public Long getId() { return id; }
    public String getPredictionId() { return predictionId; }
    public void setPredictionId(String predictionId) { this.predictionId = predictionId; }
    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }
    public IdentityEvent getEvent() { return event; }
    public void setEvent(IdentityEvent event) { this.event = event; }
    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public double getEventModelScore() { return eventModelScore; }
    public void setEventModelScore(double eventModelScore) { this.eventModelScore = eventModelScore; }
    public double getAccountRiskScore() { return accountRiskScore; }
    public void setAccountRiskScore(double accountRiskScore) { this.accountRiskScore = accountRiskScore; }
    public double getAccountThreshold() { return accountThreshold; }
    public void setAccountThreshold(double accountThreshold) { this.accountThreshold = accountThreshold; }
    public boolean isAccountThresholdCrossed() { return accountThresholdCrossed; }
    public void setAccountThresholdCrossed(boolean accountThresholdCrossed) { this.accountThresholdCrossed = accountThresholdCrossed; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public void setRiskLevel(RiskLevel riskLevel) { this.riskLevel = riskLevel; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
    public String getPredictionType() { return predictionType; }
    public void setPredictionType(String predictionType) { this.predictionType = predictionType; }
    public String getEventScoreInterpretation() { return eventScoreInterpretation; }
    public void setEventScoreInterpretation(String eventScoreInterpretation) { this.eventScoreInterpretation = eventScoreInterpretation; }
    public String getAccountAssessmentScope() { return accountAssessmentScope; }
    public void setAccountAssessmentScope(String accountAssessmentScope) { this.accountAssessmentScope = accountAssessmentScope; }
    public String getHistoricalFeaturesJson() { return historicalFeaturesJson; }
    public void setHistoricalFeaturesJson(String historicalFeaturesJson) { this.historicalFeaturesJson = historicalFeaturesJson; }
    public String getCalculatedFeaturesJson() { return calculatedFeaturesJson; }
    public void setCalculatedFeaturesJson(String calculatedFeaturesJson) { this.calculatedFeaturesJson = calculatedFeaturesJson; }
    public String getObservedSignalsJson() { return observedSignalsJson; }
    public void setObservedSignalsJson(String observedSignalsJson) { this.observedSignalsJson = observedSignalsJson; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public boolean isSimulated() { return simulated; }
    public void setSimulated(boolean simulated) { this.simulated = simulated; }
    public Instant getPredictionTimestamp() { return predictionTimestamp; }
    public void setPredictionTimestamp(Instant predictionTimestamp) { this.predictionTimestamp = predictionTimestamp; }
}
