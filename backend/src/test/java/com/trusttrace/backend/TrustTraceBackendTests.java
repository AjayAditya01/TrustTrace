package com.trusttrace.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trusttrace.backend.config.TrustTraceProperties;
import com.trusttrace.backend.entity.AlertStatus;
import com.trusttrace.backend.entity.IdentityEvent;
import com.trusttrace.backend.entity.PredictionStatus;
import com.trusttrace.backend.entity.RiskLevel;
import com.trusttrace.backend.entity.RiskPrediction;
import com.trusttrace.backend.ml.HistoricalFeatureService;
import com.trusttrace.backend.repository.IdentityEventRepository;
import com.trusttrace.backend.repository.MfaChallengeRepository;
import com.trusttrace.backend.repository.RiskPredictionRepository;
import com.trusttrace.backend.repository.SecurityAlertRepository;
import com.trusttrace.backend.repository.TrackedDeviceRepository;
import com.trusttrace.backend.repository.UserAccountRepository;
import com.trusttrace.backend.service.AlertService;
import com.trusttrace.backend.service.EmailService;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TrustTraceBackendTests {

    private static MockWebServer mlServer;

    @DynamicPropertySource
    static void registerMlProps(DynamicPropertyRegistry registry) throws IOException {
        if (mlServer == null) {
            mlServer = new MockWebServer();
            mlServer.start();
        }
        registry.add("trusttrace.ml.base-url", () -> mlServer.url("/").toString().replaceAll("/$", ""));
    }

    @AfterAll
    static void shutdownMl() throws IOException {
        if (mlServer != null) {
            mlServer.shutdown();
            mlServer = null;
        }
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private IdentityEventRepository eventRepo;
    @Autowired private RiskPredictionRepository predictionRepo;
    @Autowired private SecurityAlertRepository alertRepo;
    @Autowired private TrackedDeviceRepository deviceRepo;
    @Autowired private MfaChallengeRepository mfaChallengeRepo;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AlertService alertService;
    @Autowired private HistoricalFeatureService historicalFeatureService;
    @Autowired private TrustTraceProperties trustTraceProperties;

    @BeforeEach
    void drainRequests() throws InterruptedException {
        while (mlServer.takeRequest(10, TimeUnit.MILLISECONDS) != null) {
            // drain prior recorded requests
        }
    }

    private void enqueueHealthyMl() {
        mlServer.enqueue(new MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""
                    {"status":"healthy","models":{"cert_isolation_forest":true,"identity_temporal_random_forest":true},"identity_model_version":"3.1.0"}
                    """));
    }

    private void enqueuePrediction(double eventScore, double accountScore, boolean crossed) {
        mlServer.enqueue(new MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(String.format("""
                    {
                      "account_id": "ACC",
                      "event_id": "EVT",
                      "model": "Temporal Random Forest",
                      "model_version": "3.1.0",
                      "prediction_type": "event_level_temporal",
                      "event_model_score": %.3f,
                      "event_score_interpretation": "Uncalibrated Random Forest class-1 score, not a calibrated probability of fraud.",
                      "account_risk_score": %.3f,
                      "account_threshold": 0.57,
                      "account_threshold_crossed": %s,
                      "account_assessment_scope": "Current event and previously supplied event scores only.",
                      "historical_features": {
                        "failed_attempts_previous_24h": 0,
                        "failed_attempts_previous_72h": 0,
                        "recovery_changes_previous_7d": 0,
                        "password_resets_previous_7d": 0,
                        "profile_changes_previous_7d": 0,
                        "events_previous_24h": 0,
                        "events_previous_7d": 0
                      },
                      "calculated_features": {"hour": 14},
                      "observed_signals": {"new_device": false, "new_country": false, "mfa_failed": false, "failed_login_attempts": 0, "ip_risk_score": 0.1, "device_trust_score": 0.9},
                      "message": "%s"
                    }
                    """, eventScore, accountScore, crossed,
                        crossed ? "Account risk threshold crossed. Further investigation recommended." : "Account risk score is below the configured threshold.")));
    }

    private String loginAsAdmin() throws Exception {
        enqueueHealthyMl();
        enqueuePrediction(0.08, 0.08, false);
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"email":"admin@trusttrace.local","password":"Admin@TrustTrace2026"}
                            """))
                .andExpect(status().isOk())
                .andReturn();
        mlServer.takeRequest(); // health for login event
        mlServer.takeRequest(); // predict for login event
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void registrationLoginPasswordHashingAndJwtAuthWork() throws Exception {
        String email = "analyst-" + System.nanoTime() + "@example.com";
        MvcResult reg = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Meera Nair",
                                "email", email,
                                "password", "SecurePass123!",
                                "organization", "Blue Team"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andReturn();

        var storedUser = userRepo.findByEmailIgnoreCase(email).orElseThrow();
        assertThat(storedUser.getPasswordHash()).isNotEqualTo("SecurePass123!");
        assertThat(passwordEncoder.matches("SecurePass123!", storedUser.getPasswordHash())).isTrue();

        // Duplicate registration rejected
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Duplicate",
                                "email", email,
                                "password", "SecurePass123!"
                        ))))
                .andExpect(status().isConflict());

        // Unauthenticated protected request rejected
        mockMvc.perform(get("/api/dashboard/summary"))
                .andExpect(status().isUnauthorized());

        String userToken = objectMapper.readTree(reg.getResponse().getContentAsString()).get("token").asText();

        // USER cannot access ADMIN user management endpoint
        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // Logout revokes token
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidEventTypeRejected() throws Exception {
        String token = loginAsAdmin();
        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "eventType": "arbitrary_unknown_type",
                              "failedLoginAttempts": 0,
                              "ipRiskScore": 0.1,
                              "deviceTrustScore": 0.9,
                              "geoVelocityKmh": 0,
                              "mfaSuccess": true
                            }
                            """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void liveEventPipelineHistoricalFeaturesAlertCreationAndAdminTriage() throws Exception {
        long liveEventsBefore = eventRepo.countBySimulatedFalse();
        long suspiciousBefore = predictionRepo.countBySimulatedFalseAndAccountThresholdCrossedTrue();
        String token = loginAsAdmin();

        // 1st event: normal login (low risk -> no alert created)
        long alertsBeforeLowReal = alertRepo.count();
        enqueueHealthyMl();
        enqueuePrediction(0.09, 0.09, false);

        Instant t1 = Instant.now().minusSeconds(600);
        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("eventType", "login"),
                                Map.entry("loginSuccessful", true),
                                Map.entry("timestamp", t1.toString()),
                                Map.entry("deviceId", "DEV-001"),
                                Map.entry("deviceName", "Workstation-A"),
                                Map.entry("isNewDevice", false),
                                Map.entry("isNewCountry", false),
                                Map.entry("failedLoginAttempts", 0),
                                Map.entry("ipRiskScore", 0.05),
                                Map.entry("deviceTrustScore", 0.95),
                                Map.entry("geoVelocityKmh", 2.0),
                                Map.entry("mfaSuccess", true)
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assessment.riskLevel").value("LOW"));

        assertThat(alertRepo.count()).isEqualTo(alertsBeforeLowReal);

        mlServer.takeRequest(); // health
        mlServer.takeRequest(); // predict #1

        // 2nd event: suspicious password reset (crosses threshold -> alert created)
        enqueueHealthyMl();
        enqueuePrediction(0.84, 0.84, true);

        Instant t2 = Instant.now().minusSeconds(60);
        MvcResult secondRes = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("eventType", "password_reset"),
                                Map.entry("timestamp", t2.toString()),
                                Map.entry("deviceId", "DEV-002"),
                                Map.entry("deviceName", "Unknown-Linux"),
                                Map.entry("isNewDevice", true),
                                Map.entry("isNewCountry", true),
                                Map.entry("failedLoginAttempts", 6),
                                Map.entry("ipRiskScore", 0.88),
                                Map.entry("deviceTrustScore", 0.18),
                                Map.entry("geoVelocityKmh", 2400.0),
                                Map.entry("mfaSuccess", false)
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assessment.riskLevel").value("HIGH"))
                .andExpect(jsonPath("$.assessment.accountThresholdCrossed").value(true))
                .andReturn();

        mlServer.takeRequest(); // health #2
        RecordedRequest mlReq2 = mlServer.takeRequest();
        JsonNode sentPayload = objectMapper.readTree(mlReq2.getBody().readUtf8());
        assertThat(sentPayload.get("history").size()).isGreaterThanOrEqualTo(1);
        assertThat(sentPayload.get("previous_event_scores").size()).isGreaterThanOrEqualTo(1);
        assertThat(sentPayload.get("previous_event_model_version").asText()).isEqualTo("3.1.0");

        // Alert was created with simulated=false and can be updated by ADMIN
        MvcResult alertsRes = mockMvc.perform(get("/api/alerts?riskLevel=HIGH")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("NEW"))
                .andExpect(jsonPath("$[0].simulated").value(false))
                .andReturn();

        String alertId = objectMapper.readTree(alertsRes.getResponse().getContentAsString())
                .get(0).get("alertId").asText();

        assertThat(alertRepo.findByAlertId(alertId).orElseThrow().isSimulated()).isFalse();

        mockMvc.perform(get("/api/incidents/" + alertId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulated").value(false));

        mockMvc.perform(patch("/api/alerts/" + alertId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"status":"INVESTIGATING","investigationNotes":"Verified anomalous velocity."}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVESTIGATING"))
                .andExpect(jsonPath("$.investigationNotes").value("Verified anomalous velocity."));

        // Dashboard reflects real persisted database records (login + 2 ingested events)
        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSecurityEvents").value(liveEventsBefore + 3))
                .andExpect(jsonPath("$.suspiciousEvents").value(suspiciousBefore + 1));

        assertThat(secondRes.getResponse().getStatus()).isEqualTo(201);
    }

    @Test
    void mlUnavailablePreservesEventAndRetryIsIdempotent() throws Exception {
        String token = loginAsAdmin();
        String customEventId = "EVT-RETRY-" + System.nanoTime();

        // Health fails or returns 503, predict returns 503
        mlServer.enqueue(new MockResponse().setResponseCode(503));
        mlServer.enqueue(new MockResponse().setResponseCode(503));

        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("eventId", customEventId),
                                Map.entry("eventType", "login"),
                                Map.entry("timestamp", Instant.now().minusSeconds(30).toString()),
                                Map.entry("isNewDevice", false),
                                Map.entry("isNewCountry", false),
                                Map.entry("failedLoginAttempts", 0),
                                Map.entry("ipRiskScore", 0.2),
                                Map.entry("deviceTrustScore", 0.8),
                                Map.entry("geoVelocityKmh", 5.0),
                                Map.entry("mfaSuccess", true)
                        ))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("ML_SERVICE_UNAVAILABLE"))
                .andExpect(jsonPath("$.eventId").value(customEventId))
                .andExpect(jsonPath("$.retryable").value(true));

        var preserved = eventRepo.findByEventId(customEventId).orElseThrow();
        assertThat(preserved.getPredictionStatus().name()).isEqualTo("ML_UNAVAILABLE");

        // Retry now succeeds
        enqueueHealthyMl();
        enqueuePrediction(0.14, 0.14, false);

        mockMvc.perform(post("/api/events/" + customEventId + "/retry-prediction")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.event.predictionStatus").value("SCORED"))
                .andExpect(jsonPath("$.assessment.eventModelScore").value(0.14));

        long countBefore = predictionRepo.count();

        // Second retry is idempotent and does NOT call ML or duplicate prediction
        mockMvc.perform(post("/api/events/" + customEventId + "/retry-prediction")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assessment.eventModelScore").value(0.14));

        assertThat(predictionRepo.count()).isEqualTo(countBefore);
    }

    @Test
    void simulationRunsThroughPipelineWithoutPollutingLiveDashboard() throws Exception {
        String token = loginAsAdmin();
        long liveEventsBefore = eventRepo.countBySimulatedFalse();
        long liveActiveAlertsBefore = alertRepo.countBySimulatedFalseAndStatusIn(
                List.of(AlertStatus.NEW, AlertStatus.INVESTIGATING)
        );
        MvcResult summaryBeforeRes = mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode summaryBefore = objectMapper.readTree(summaryBeforeRes.getResponse().getContentAsString());

        enqueuePrediction(0.91, 0.91, true);

        MvcResult simRes = mockMvc.perform(post("/api/simulations/run")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "scenarioKey": "foreign_login",
                              "accountId": "SIM_ACC_103",
                              "timestamp": "2026-12-01T10:30:00Z",
                              "eventType": "login",
                              "isNewDevice": true,
                              "isNewCountry": true,
                              "failedLoginAttempts": 3,
                              "ipRiskScore": 0.85,
                              "deviceTrustScore": 0.2,
                              "geoVelocityKmh": 2200,
                              "mfaSuccess": false,
                              "lastLoginAt": "2026-12-01T02:00:00Z",
                              "history": [],
                              "previousEventScores": []
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulated").value(true))
                .andExpect(jsonPath("$.accountThresholdCrossed").value(true))
                .andReturn();

        String simEventId = objectMapper.readTree(simRes.getResponse().getContentAsString())
                .get("eventId").asText();

        assertThat(eventRepo.countBySimulatedFalse()).isEqualTo(liveEventsBefore);
        assertThat(alertRepo.countBySimulatedFalseAndStatusIn(
                List.of(AlertStatus.NEW, AlertStatus.INVESTIGATING)
        )).isEqualTo(liveActiveAlertsBefore);

        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSecurityEvents").value(summaryBefore.get("totalSecurityEvents").asLong()))
                .andExpect(jsonPath("$.activeAlerts").value(summaryBefore.get("activeAlerts").asLong()));

        // High-risk simulated event generated a persisted simulated alert:
        // excluded from admin live notifications, genuine incidents, and live dashboard,
        // while still accessible to the initiator via /api/simulations/alerts.
        var simEvent = eventRepo.findByEventId(simEventId).orElseThrow();
        var simPrediction = predictionRepo.findByEventId(simEventId).orElseThrow();
        var simAlert = alertRepo.findByEvent_Id(simEvent.getId()).orElseThrow();
        assertThat(simAlert.isSimulated()).isTrue();
        assertThat(simAlert.getRiskLevel()).isEqualTo(RiskLevel.HIGH);

        // Calling createAlertIfWarranted again for the same event does not create a duplicate alert
        long alertCountBeforeDupCheck = alertRepo.count();
        alertService.createAlertIfWarranted(simEvent, simPrediction);
        assertThat(alertRepo.count()).isEqualTo(alertCountBeforeDupCheck);

        mockMvc.perform(get("/api/alerts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.simulated == true)]").isEmpty())
                .andExpect(jsonPath("$[?(@.eventId == '" + simEventId + "')]").isEmpty());

        mockMvc.perform(get("/api/incidents")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.incidentId == '" + simAlert.getAlertId() + "')]").isEmpty());

        mockMvc.perform(get("/api/incidents/" + simAlert.getAlertId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/simulations/alerts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.eventId == '" + simEventId + "')].simulated").value(true));

        mockMvc.perform(get("/api/simulations/history")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].scenarioKey").value("foreign_login"));
    }

    @Test
    void lowRiskSimulationDoesNotGenerateAlertAndUserIsolationPreservedForSimulatedAlerts() throws Exception {
        String userAEmail = "sim-user-a-" + System.nanoTime() + "@example.com";
        String userBEmail = "sim-user-b-" + System.nanoTime() + "@example.com";

        MvcResult regA = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Sim User A",
                                "email", userAEmail,
                                "password", "SecurePass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String tokenA = objectMapper.readTree(regA.getResponse().getContentAsString()).get("token").asText();

        MvcResult regB = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Sim User B",
                                "email", userBEmail,
                                "password", "SecurePass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String tokenB = objectMapper.readTree(regB.getResponse().getContentAsString()).get("token").asText();

        // Low-risk simulation -> no alert created
        long alertsBeforeLowSim = alertRepo.count();
        enqueuePrediction(0.08, 0.08, false);
        mockMvc.perform(post("/api/simulations/run")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "scenarioKey": "normal_login",
                              "accountId": "SIM_ACC_LOW",
                              "timestamp": "2026-12-01T10:30:00Z",
                              "eventType": "login",
                              "isNewDevice": false,
                              "isNewCountry": false,
                              "failedLoginAttempts": 0,
                              "ipRiskScore": 0.05,
                              "deviceTrustScore": 0.95,
                              "geoVelocityKmh": 2,
                              "mfaSuccess": true,
                              "history": [],
                              "previousEventScores": []
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riskLevel").value("LOW"))
                .andExpect(jsonPath("$.accountThresholdCrossed").value(false));

        assertThat(alertRepo.count()).isEqualTo(alertsBeforeLowSim);

        // High-risk / threshold-crossing simulation by User A -> alert created and visible only to User A (and admins)
        enqueuePrediction(0.8792, 0.8792, true);
        MvcResult highSimRes = mockMvc.perform(post("/api/simulations/run")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "scenarioKey": "suspicious_password_reset",
                              "accountId": "SIM_ACC_105",
                              "timestamp": "2026-12-01T11:30:00Z",
                              "eventType": "password_reset",
                              "isNewDevice": true,
                              "isNewCountry": true,
                              "failedLoginAttempts": 4,
                              "ipRiskScore": 0.86,
                              "deviceTrustScore": 0.15,
                              "geoVelocityKmh": 1900,
                              "mfaSuccess": false,
                              "history": [],
                              "previousEventScores": []
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulated").value(true))
                .andExpect(jsonPath("$.accountThresholdCrossed").value(true))
                .andReturn();

        String highSimEventId = objectMapper.readTree(highSimRes.getResponse().getContentAsString())
                .get("eventId").asText();
        var highSimEvent = eventRepo.findByEventId(highSimEventId).orElseThrow();
        var highSimAlert = alertRepo.findByEvent_Id(highSimEvent.getId()).orElseThrow();
        assertThat(highSimAlert.isSimulated()).isTrue();

        // User A sees their simulated alert in /api/simulations/alerts and /api/alerts, but NOT in /api/incidents
        mockMvc.perform(get("/api/simulations/alerts")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].alertId").value(highSimAlert.getAlertId()))
                .andExpect(jsonPath("$[0].simulated").value(true));

        mockMvc.perform(get("/api/alerts")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].alertId").value(highSimAlert.getAlertId()))
                .andExpect(jsonPath("$[0].simulated").value(true));

        mockMvc.perform(get("/api/incidents")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        // User B does NOT see User A's simulated alert and gets 403 on direct access
        mockMvc.perform(get("/api/alerts")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get("/api/simulations/alerts")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get("/api/alerts/" + highSimAlert.getAlertId())
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/alerts/" + highSimAlert.getAlertId() + "/acknowledge")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // Status remained NEW after unauthorized acknowledge attempt
        assertThat(alertRepo.findByAlertId(highSimAlert.getAlertId()).orElseThrow().getStatus())
                .isEqualTo(AlertStatus.NEW);

        // Owner User A acknowledges their simulated alert -> persisted as RESOLVED in H2
        mockMvc.perform(post("/api/alerts/" + highSimAlert.getAlertId() + "/acknowledge")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alertId").value(highSimAlert.getAlertId()))
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.acknowledged").value(true))
                .andExpect(jsonPath("$.simulated").value(true));

        assertThat(alertRepo.findByAlertId(highSimAlert.getAlertId()).orElseThrow().getStatus())
                .isEqualTo(AlertStatus.RESOLVED);

        // Reloading /api/simulations/alerts returns persisted RESOLVED status (does not revert)
        mockMvc.perform(get("/api/simulations/alerts")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].alertId").value(highSimAlert.getAlertId()))
                .andExpect(jsonPath("$[0].status").value("RESOLVED"))
                .andExpect(jsonPath("$[0].acknowledged").value(true));

        // Legacy simulated alert stuck in INVESTIGATING also transitions to RESOLVED on acknowledge
        var stuckAlert = alertRepo.findByAlertId(highSimAlert.getAlertId()).orElseThrow();
        stuckAlert.setStatus(AlertStatus.INVESTIGATING);
        alertRepo.saveAndFlush(stuckAlert);

        mockMvc.perform(post("/api/alerts/" + highSimAlert.getAlertId() + "/acknowledge")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.acknowledged").value(true));

        assertThat(alertRepo.findByAlertId(highSimAlert.getAlertId()).orElseThrow().getStatus())
                .isEqualTo(AlertStatus.RESOLVED);

        // Admin live notifications and admin simulation alerts exclude User A's simulated alert
        String adminToken = loginAsAdmin();
        mockMvc.perform(get("/api/alerts")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.alertId == '" + highSimAlert.getAlertId() + "')]").isEmpty())
                .andExpect(jsonPath("$[?(@.simulated == true)]").isEmpty());

        mockMvc.perform(get("/api/simulations/alerts")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.alertId == '" + highSimAlert.getAlertId() + "')]").isEmpty());
    }

    @Test
    void affectedUserAndAdminSeeGenuineRealAlertWhileOtherUsersAreIsolated() throws Exception {
        String userCEmail = "real-user-c-" + System.nanoTime() + "@example.com";
        String userDEmail = "real-user-d-" + System.nanoTime() + "@example.com";

        MvcResult regC = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Real User C",
                                "email", userCEmail,
                                "password", "SecurePass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String tokenC = objectMapper.readTree(regC.getResponse().getContentAsString()).get("token").asText();

        MvcResult regD = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Real User D",
                                "email", userDEmail,
                                "password", "SecurePass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String tokenD = objectMapper.readTree(regD.getResponse().getContentAsString()).get("token").asText();

        enqueueHealthyMl();
        enqueuePrediction(0.89, 0.89, true);

        MvcResult eventRes = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + tokenC)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("eventType", "login"),
                                Map.entry("loginSuccessful", false),
                                Map.entry("timestamp", Instant.now().minusSeconds(45).toString()),
                                Map.entry("deviceId", "DEV-USERC-1"),
                                Map.entry("deviceName", "Suspicious-Host"),
                                Map.entry("isNewDevice", true),
                                Map.entry("isNewCountry", true),
                                Map.entry("failedLoginAttempts", 5),
                                Map.entry("ipRiskScore", 0.9),
                                Map.entry("deviceTrustScore", 0.12),
                                Map.entry("geoVelocityKmh", 2800.0),
                                Map.entry("mfaSuccess", false)
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assessment.riskLevel").value("HIGH"))
                .andReturn();

        String eventId = objectMapper.readTree(eventRes.getResponse().getContentAsString())
                .get("event").get("eventId").asText();
        var realEvent = eventRepo.findByEventId(eventId).orElseThrow();
        var realAlert = alertRepo.findByEvent_Id(realEvent.getId()).orElseThrow();
        assertThat(realAlert.isSimulated()).isFalse();

        // Affected user C sees their genuine alert in /api/alerts, /api/incidents, and /api/dashboard/summary
        mockMvc.perform(get("/api/alerts")
                        .header("Authorization", "Bearer " + tokenC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].alertId").value(realAlert.getAlertId()))
                .andExpect(jsonPath("$[0].simulated").value(false));

        mockMvc.perform(get("/api/incidents")
                        .header("Authorization", "Bearer " + tokenC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].incidentId").value(realAlert.getAlertId()))
                .andExpect(jsonPath("$[0].simulated").value(false));

        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + tokenC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeAlerts").value(1));

        // Real alert does not appear in simulation alerts
        mockMvc.perform(get("/api/simulations/alerts")
                        .header("Authorization", "Bearer " + tokenC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        // Admin sees user C's genuine alert in /api/alerts and /api/incidents
        String adminToken = loginAsAdmin();
        mockMvc.perform(get("/api/alerts")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.alertId == '" + realAlert.getAlertId() + "')].simulated").value(false));

        mockMvc.perform(get("/api/incidents")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.incidentId == '" + realAlert.getAlertId() + "')].simulated").value(false));

        // Unrelated user D cannot see or access user C's genuine alert
        mockMvc.perform(get("/api/alerts")
                        .header("Authorization", "Bearer " + tokenD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get("/api/alerts/" + realAlert.getAlertId())
                        .header("Authorization", "Bearer " + tokenD))
                .andExpect(status().isForbidden());

        // Real alert acknowledge still transitions NEW -> INVESTIGATING, and admin can resolve it
        mockMvc.perform(post("/api/alerts/" + realAlert.getAlertId() + "/acknowledge")
                        .header("Authorization", "Bearer " + tokenC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVESTIGATING"))
                .andExpect(jsonPath("$.acknowledged").value(true));

        assertThat(alertRepo.findByAlertId(realAlert.getAlertId()).orElseThrow().getStatus())
                .isEqualTo(AlertStatus.INVESTIGATING);

        mockMvc.perform(patch("/api/alerts/" + realAlert.getAlertId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"status":"RESOLVED","investigationNotes":"Real alert resolved by admin."}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));
    }

    @Test
    void genuineLoginRecordsEventRunsMlPersistsPredictionAndHandlesRiskAndFailures() throws Exception {
        String email = "login-flow-" + System.nanoTime() + "@example.com";
        String password = "LoginFlowPass123!";

        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Genuine Login Tester",
                                "email", email,
                                "password", password
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String publicId = objectMapper.readTree(regRes.getResponse().getContentAsString())
                .get("user").get("id").asText();

        // 1a. Unknown email failed authentication must NOT create any event, prediction, or alert
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "nonexistent-" + System.nanoTime() + "@example.com",
                                "password", "WrongPassword!"
                        ))))
                .andExpect(status().isUnauthorized());

        assertThat(eventRepo.findByAccountIdOrderByEventTimestampDesc(publicId)).isEmpty();
        assertThat(predictionRepo.findByAccountIdOrderByPredictionTimestampDesc(publicId)).isEmpty();
        assertThat(alertRepo.findByAccountIdOrderByCreatedAtDesc(publicId)).isEmpty();

        // 1b. Failed authentication for an existing account records a genuine failed login event without enrolling the device
        enqueueHealthyMl();
        enqueuePrediction(0.22, 0.22, false);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "WrongPassword!",
                                "deviceId", "DEV-CHROME-PRIMARY",
                                "loginAttemptId", "failed-1-" + System.nanoTime()
                        ))))
                .andExpect(status().isUnauthorized());

        mlServer.takeRequest(); // health
        mlServer.takeRequest(); // predict for failed login event

        var eventsAfterFail = eventRepo.findByAccountIdOrderByEventTimestampDesc(publicId);
        assertThat(eventsAfterFail).hasSize(1);
        assertThat(eventsAfterFail.get(0).isSimulated()).isFalse();
        assertThat(eventsAfterFail.get(0).getEventType()).isEqualTo("login");
        assertThat(eventsAfterFail.get(0).getLoginSuccessful()).isFalse();
        assertThat(eventsAfterFail.get(0).getFailedLoginAttempts()).isEqualTo(1);
        assertThat(deviceRepo.findByDeviceIdAndAccountId("DEV-CHROME-PRIMARY", publicId)).isEmpty();
        assertThat(alertRepo.findByAccountIdOrderByCreatedAtDesc(publicId)).isEmpty();

        // 2. Successful low-risk genuine login creates non-simulated event + ML prediction with prior failed attempt count, NO alert
        String attempt1 = "attempt-1-" + System.nanoTime();
        enqueueHealthyMl();
        enqueuePrediction(0.11, 0.22, false);

        MvcResult login1 = mockMvc.perform(post("/api/auth/login")
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/130.0.0.0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password,
                                "deviceId", "DEV-CHROME-PRIMARY",
                                "deviceName", "Chrome on Windows",
                                "browser", "Chrome",
                                "operatingSystem", "Windows",
                                "loginAttemptId", attempt1
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        String userToken = objectMapper.readTree(login1.getResponse().getContentAsString()).get("token").asText();

        mlServer.takeRequest(); // health
        RecordedRequest loginMlReq1 = mlServer.takeRequest();
        JsonNode loginMlBody1 = objectMapper.readTree(loginMlReq1.getBody().readUtf8());
        assertThat(loginMlBody1.get("account_id").asText()).isEqualTo(publicId);
        assertThat(loginMlBody1.get("event_type").asText()).isEqualTo("login");
        assertThat(loginMlBody1.get("failed_login_attempts").asInt()).isEqualTo(1);
        assertThat(loginMlBody1.get("history").size()).isEqualTo(1);
        assertThat(loginMlBody1.get("history").get(0).get("failed_login_attempts").asInt()).isEqualTo(1);

        var userEvents1 = eventRepo.findByAccountIdOrderByEventTimestampDesc(publicId);
        assertThat(userEvents1).hasSize(2);
        var loginEvt1 = userEvents1.get(0);
        assertThat(loginEvt1.isSimulated()).isFalse();
        assertThat(loginEvt1.getEventType()).isEqualTo("login");
        assertThat(loginEvt1.getLoginSuccessful()).isTrue();
        assertThat(loginEvt1.getFailedLoginAttempts()).isEqualTo(1);
        assertThat(loginEvt1.getPredictionStatus()).isEqualTo(PredictionStatus.SCORED);
        assertThat(loginEvt1.getMetadataJson()).isNull();

        var userPreds1 = predictionRepo.findByAccountIdOrderByPredictionTimestampDesc(publicId);
        assertThat(userPreds1).hasSize(2);
        assertThat(userPreds1.get(0).isSimulated()).isFalse();
        assertThat(userPreds1.get(0).getRiskLevel()).isEqualTo(RiskLevel.LOW);
        assertThat(alertRepo.findByAccountIdOrderByCreatedAtDesc(publicId)).isEmpty();

        // Visible in Threat Detection API for the logged-in user
        mockMvc.perform(get("/api/threats/assessments")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventId").value(loginEvt1.getEventId()))
                .andExpect(jsonPath("$[0].accountId").value(publicId))
                .andExpect(jsonPath("$[0].simulated").value(false))
                .andExpect(jsonPath("$[0].riskLevel").value("LOW"));

        // 3. Replaying the same loginAttemptId prevents duplicate event recording
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password,
                                "deviceId", "DEV-CHROME-PRIMARY",
                                "loginAttemptId", attempt1
                        ))))
                .andExpect(status().isOk());
        assertThat(eventRepo.findByAccountIdOrderByEventTimestampDesc(publicId)).hasSize(2);

        // 4. High-risk genuine login from a new incognito device creates event + HIGH prediction + real alert
        String attempt2 = "attempt-2-" + System.nanoTime();
        enqueueHealthyMl();
        enqueuePrediction(0.86, 0.86, true);

        MvcResult login2 = mockMvc.perform(post("/api/auth/login")
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/130.0.0.0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password,
                                "deviceId", "DEV-CHROME-INCOGNITO",
                                "deviceName", "Chrome on Windows",
                                "browser", "Chrome",
                                "operatingSystem", "Windows",
                                "loginAttemptId", attempt2
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String userToken2 = objectMapper.readTree(login2.getResponse().getContentAsString()).get("token").asText();

        mlServer.takeRequest(); // health
        RecordedRequest loginMlReq2 = mlServer.takeRequest();
        JsonNode loginMlBody2 = objectMapper.readTree(loginMlReq2.getBody().readUtf8());
        assertThat(loginMlBody2.get("is_new_device").asInt()).isEqualTo(1);
        assertThat(loginMlBody2.get("is_new_country").asInt()).isEqualTo(0);
        assertThat(loginMlBody2.get("failed_login_attempts").asInt()).isEqualTo(0);
        assertThat(loginMlBody2.get("mfa_success").asInt()).isEqualTo(1);
        assertThat(loginMlBody2.get("device_trust_score").asDouble()).isEqualTo(0.45);

        var userEvents2 = eventRepo.findByAccountIdOrderByEventTimestampDesc(publicId);
        assertThat(userEvents2).hasSize(3);
        var loginEvt2 = userEvents2.get(0);
        assertThat(loginEvt2.isNewDevice()).isTrue();
        assertThat(loginEvt2.getDeviceTrustScore()).isEqualTo(0.45);
        assertThat(loginEvt2.isSimulated()).isFalse();

        var incognitoDevice = deviceRepo.findByDeviceIdAndAccountId("DEV-CHROME-INCOGNITO", publicId).orElseThrow();
        assertThat(incognitoDevice.isTrusted()).isFalse();
        assertThat(incognitoDevice.getTrustScore()).isEqualTo(0.45);

        var userAlerts = alertRepo.findByAccountIdOrderByCreatedAtDesc(publicId);
        assertThat(userAlerts).hasSize(1);
        assertThat(userAlerts.get(0).isSimulated()).isFalse();
        assertThat(userAlerts.get(0).getRiskLevel()).isEqualTo(RiskLevel.HIGH);

        // User sees the new high-risk login in Threat Detection and genuine Alerts
        mockMvc.perform(get("/api/threats/assessments")
                        .header("Authorization", "Bearer " + userToken2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventId").value(loginEvt2.getEventId()))
                .andExpect(jsonPath("$[0].riskLevel").value("HIGH"));

        mockMvc.perform(get("/api/alerts")
                        .header("Authorization", "Bearer " + userToken2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventId").value(loginEvt2.getEventId()))
                .andExpect(jsonPath("$[0].simulated").value(false));
    }

    @Test
    void untrustedTrackedDeviceDoesNotReceiveHighTrustScoreOnLogin() throws Exception {
        String email = "device-trust-" + System.nanoTime() + "@example.com";
        String password = "DeviceTrustPass123!";

        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Device Trust Tester",
                                "email", email,
                                "password", password
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String publicId = objectMapper.readTree(regRes.getResponse().getContentAsString())
                .get("user").get("id").asText();
        String regToken = objectMapper.readTree(regRes.getResponse().getContentAsString())
                .get("token").asText();

        // Manually ingested event with isNewDevice=true and client-supplied deviceTrustScore=0.90
        // must still store TrackedDevice as untrusted with capped trustScore <= 0.45.
        enqueueHealthyMl();
        enqueuePrediction(0.28, 0.28, false);
        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + regToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("eventType", "login"),
                                Map.entry("loginSuccessful", true),
                                Map.entry("timestamp", Instant.now().minusSeconds(120).toString()),
                                Map.entry("deviceId", "DEV-MANUAL-NEW"),
                                Map.entry("deviceName", "Manual-Browser"),
                                Map.entry("isNewDevice", true),
                                Map.entry("isNewCountry", false),
                                Map.entry("failedLoginAttempts", 0),
                                Map.entry("ipRiskScore", 0.10),
                                Map.entry("deviceTrustScore", 0.90),
                                Map.entry("geoVelocityKmh", 0.0),
                                Map.entry("mfaSuccess", true)
                        ))))
                .andExpect(status().isCreated());
        mlServer.takeRequest();
        mlServer.takeRequest();

        var storedDevice = deviceRepo.findByDeviceIdAndAccountId("DEV-MANUAL-NEW", publicId).orElseThrow();
        assertThat(storedDevice.isTrusted()).isFalse();
        assertThat(storedDevice.getTrustScore()).isLessThanOrEqualTo(0.45);

        // Subsequent genuine login on that untrusted device also uses capped trust score <= 0.45
        enqueueHealthyMl();
        enqueuePrediction(0.18, 0.28, false);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password,
                                "deviceId", "DEV-MANUAL-NEW",
                                "loginAttemptId", "untrusted-login-" + System.nanoTime()
                        ))))
                .andExpect(status().isOk());

        mlServer.takeRequest();
        RecordedRequest mlReq = mlServer.takeRequest();
        JsonNode mlBody = objectMapper.readTree(mlReq.getBody().readUtf8());
        assertThat(mlBody.get("device_trust_score").asDouble()).isLessThanOrEqualTo(0.45);
        assertThat(mlBody.get("is_new_country").asInt()).isEqualTo(0);
        assertThat(mlBody.get("mfa_success").asInt()).isEqualTo(1);
        assertThat(mlBody.get("failed_login_attempts").asInt()).isEqualTo(0);
    }

    @Test
    void failedLoginWindowQueriesAndHistoricalFeaturesCountOnlyFailedLogins() throws Exception {
        String email = "failed-window-" + System.nanoTime() + "@example.com";
        String password = "WindowPass123!";

        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Window Tester",
                                "email", email,
                                "password", password
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String publicId = objectMapper.readTree(regRes.getResponse().getContentAsString())
                .get("user").get("id").asText();
        var user = userRepo.findByPublicId(publicId).orElseThrow();
        String regToken = objectMapper.readTree(regRes.getResponse().getContentAsString())
                .get("token").asText();

        Instant now = Instant.now();

        // Older genuine failed login 48h ago (outside 24h, inside 72h) even with failedLoginAttempts=0 on the row
        IdentityEvent oldFailedLogin = new IdentityEvent();
        oldFailedLogin.setEventId("EVT-OLD-FAIL-" + System.nanoTime());
        oldFailedLogin.setAccountId(publicId);
        oldFailedLogin.setUserAccount(user);
        oldFailedLogin.setEventType("login");
        oldFailedLogin.setLoginSuccessful(false);
        oldFailedLogin.setEventTimestamp(now.minus(48, ChronoUnit.HOURS));
        oldFailedLogin.setNewDevice(false);
        oldFailedLogin.setNewCountry(false);
        oldFailedLogin.setFailedLoginAttempts(0);
        oldFailedLogin.setIpRiskScore(0.10);
        oldFailedLogin.setDeviceTrustScore(0.85);
        oldFailedLogin.setGeoVelocityKmh(0.0);
        oldFailedLogin.setMfaSuccess(false);
        oldFailedLogin.setSimulated(false);
        oldFailedLogin.setPredictionStatus(PredictionStatus.SCORED);
        eventRepo.saveAndFlush(oldFailedLogin);

        // Simulated failed login inside 24h must NOT be counted
        IdentityEvent simFailedLogin = new IdentityEvent();
        simFailedLogin.setEventId("SIM-FAIL-" + System.nanoTime());
        simFailedLogin.setAccountId(publicId);
        simFailedLogin.setUserAccount(user);
        simFailedLogin.setEventType("login");
        simFailedLogin.setLoginSuccessful(false);
        simFailedLogin.setEventTimestamp(now.minus(1, ChronoUnit.HOURS));
        simFailedLogin.setNewDevice(false);
        simFailedLogin.setNewCountry(false);
        simFailedLogin.setFailedLoginAttempts(4);
        simFailedLogin.setIpRiskScore(0.90);
        simFailedLogin.setDeviceTrustScore(0.15);
        simFailedLogin.setGeoVelocityKmh(0.0);
        simFailedLogin.setMfaSuccess(false);
        simFailedLogin.setSimulated(true);
        simFailedLogin.setPredictionStatus(PredictionStatus.SCORED);
        eventRepo.saveAndFlush(simFailedLogin);

        // Two genuine successful logins inside 24h must NOT inflate failed-login counts
        for (int i = 0; i < 2; i++) {
            enqueueHealthyMl();
            enqueuePrediction(0.08, 0.08, false);
            mockMvc.perform(post("/api/events")
                            .header("Authorization", "Bearer " + regToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.ofEntries(
                                    Map.entry("eventType", "login"),
                                    Map.entry("loginSuccessful", true),
                                    Map.entry("timestamp", now.minusSeconds(600L - (i * 60L)).toString()),
                                    Map.entry("deviceId", "DEV-WIN-OK"),
                                    Map.entry("deviceName", "Workstation"),
                                    Map.entry("isNewDevice", false),
                                    Map.entry("isNewCountry", false),
                                    Map.entry("failedLoginAttempts", 0),
                                    Map.entry("ipRiskScore", 0.05),
                                    Map.entry("deviceTrustScore", 0.90),
                                    Map.entry("geoVelocityKmh", 0.0),
                                    Map.entry("mfaSuccess", true)
                            ))))
                    .andExpect(status().isCreated());
            mlServer.takeRequest();
            mlServer.takeRequest();
        }

        // Two real failed /api/auth/login attempts in the last 24h
        for (int i = 0; i < 2; i++) {
            enqueueHealthyMl();
            enqueuePrediction(0.25, 0.25, false);
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "email", email,
                                    "password", "WrongPass-" + i,
                                    "deviceId", "DEV-WIN-OK",
                                    "loginAttemptId", "fail-win-" + i + "-" + System.nanoTime()
                            ))))
                    .andExpect(status().isUnauthorized());
            mlServer.takeRequest();
            mlServer.takeRequest();
        }

        Instant checkAt = Instant.now();
        assertThat(eventRepo.countFailedLoginsInWindow(publicId, checkAt.minus(24, ChronoUnit.HOURS), checkAt))
                .isEqualTo(2);
        assertThat(eventRepo.countFailedLoginsInWindow(publicId, checkAt.minus(72, ChronoUnit.HOURS), checkAt))
                .isEqualTo(3);

        var summary = historicalFeatureService.extractHistoricalFeatureSummary(publicId, checkAt);
        assertThat(summary.failedAttempts24h()).isEqualTo(2);
        assertThat(summary.failedAttempts72h()).isEqualTo(3);

        // Next successful login sends the accurate failed_login_attempts=2 and history window entries (sum=2 in 24h, sum=3 in 72h)
        enqueueHealthyMl();
        enqueuePrediction(0.32, 0.32, false);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password,
                                "deviceId", "DEV-WIN-OK",
                                "loginAttemptId", "ok-win-1-" + System.nanoTime()
                        ))))
                .andExpect(status().isOk());

        mlServer.takeRequest();
        RecordedRequest mlReq = mlServer.takeRequest();
        JsonNode mlBody = objectMapper.readTree(mlReq.getBody().readUtf8());
        assertThat(mlBody.get("failed_login_attempts").asInt()).isEqualTo(2);

        Instant reqTs = Instant.parse(mlBody.get("timestamp").asText());
        int sum24h = 0;
        int sum72h = 0;
        for (JsonNode hist : mlBody.get("history")) {
            Instant hTs = Instant.parse(hist.get("timestamp").asText());
            int failed = hist.get("failed_login_attempts").asInt();
            if (!hTs.isBefore(reqTs.minus(24, ChronoUnit.HOURS)) && hTs.isBefore(reqTs)) {
                sum24h += failed;
            }
            if (!hTs.isBefore(reqTs.minus(72, ChronoUnit.HOURS)) && hTs.isBefore(reqTs)) {
                sum72h += failed;
            }
        }
        assertThat(sum24h).isEqualTo(2);
        assertThat(sum72h).isEqualTo(3);

        // Subsequent clean login must not double-count the previous successful login's failed_login_attempts=2
        enqueueHealthyMl();
        enqueuePrediction(0.10, 0.32, false);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password,
                                "deviceId", "DEV-WIN-OK",
                                "loginAttemptId", "ok-win-2-" + System.nanoTime()
                        ))))
                .andExpect(status().isOk());

        mlServer.takeRequest();
        RecordedRequest mlReq2 = mlServer.takeRequest();
        JsonNode mlBody2 = objectMapper.readTree(mlReq2.getBody().readUtf8());
        assertThat(mlBody2.get("failed_login_attempts").asInt()).isEqualTo(0);

        Instant req2Ts = Instant.parse(mlBody2.get("timestamp").asText());
        int sum24hAfter = 0;
        for (JsonNode hist : mlBody2.get("history")) {
            Instant hTs = Instant.parse(hist.get("timestamp").asText());
            if (!hTs.isBefore(req2Ts.minus(24, ChronoUnit.HOURS)) && hTs.isBefore(req2Ts)) {
                sum24hAfter += hist.get("failed_login_attempts").asInt();
            }
        }
        assertThat(sum24hAfter).isEqualTo(2);
    }

    @Test
    void dynamicMfaChallengeEnforcedAfterThreeConsecutiveFailedLogins() throws Exception {
        String email = "mfa-trigger-" + System.nanoTime() + "@example.com";
        String password = "MfaTriggerPass123!";

        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "MFA Trigger Tester",
                                "email", email,
                                "password", password
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String publicId = objectMapper.readTree(regRes.getResponse().getContentAsString())
                .get("user").get("id").asText();

        // Fail authentication 3 times in a row within 24 hours
        for (int i = 0; i < 3; i++) {
            enqueueHealthyMl();
            enqueuePrediction(0.30, 0.30, false);
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "email", email,
                                    "password", "WrongPass-" + i,
                                    "deviceId", "DEV-MFA-TEST",
                                    "loginAttemptId", "mfa-fail-" + i + "-" + System.nanoTime()
                            ))))
                    .andExpect(status().isUnauthorized());
            mlServer.takeRequest();
            mlServer.takeRequest();
        }

        // Attach temporary log appender to capture the real SecureRandom OTP generated on challenge creation
        Logger mfaLogger = (Logger) LoggerFactory.getLogger(EmailService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        mfaLogger.addAppender(appender);

        String challengeId;
        String otpCode;
        try {
            // Correct password now triggers MFA_REQUIRED instead of returning a JWT
            MvcResult mfaRes = mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "email", email,
                                    "password", password,
                                    "deviceId", "DEV-MFA-TEST",
                                    "loginAttemptId", "mfa-pwd-ok-" + System.nanoTime()
                            ))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("MFA_REQUIRED"))
                    .andExpect(jsonPath("$.token").isEmpty())
                    .andExpect(jsonPath("$.challengeId").isNotEmpty())
                    .andExpect(jsonPath("$.recentFailedAttempts").value(3))
                    .andReturn();

            JsonNode mfaBody = objectMapper.readTree(mfaRes.getResponse().getContentAsString());
            challengeId = mfaBody.get("challengeId").asText();

            String logMsg = appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .filter(msg -> msg.contains(challengeId))
                    .findFirst()
                    .orElseThrow();
            otpCode = logMsg.substring(logMsg.lastIndexOf(": ") + 2).trim();
            assertThat(otpCode).matches("\\d{6}");
        } finally {
            mfaLogger.detachAppender(appender);
            appender.stop();
        }

        var storedChallenge = mfaChallengeRepo.findByChallengeId(challengeId).orElseThrow();
        assertThat(storedChallenge.isConsumed()).isFalse();
        assertThat(storedChallenge.getFailedAttemptsSnapshot()).isEqualTo(3);

        // Wrong MFA code must fail with 401, increment verificationAttempts, and record a failed login event
        String wrongOtp = otpCode.equals("000000") ? "999999" : "000000";
        enqueueHealthyMl();
        enqueuePrediction(0.55, 0.55, false);
        mockMvc.perform(post("/api/auth/mfa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "challengeId", challengeId,
                                "code", wrongOtp,
                                "deviceId", "DEV-MFA-TEST",
                                "loginAttemptId", "mfa-verify-fail-" + System.nanoTime()
                        ))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_MFA_CODE"));
        mlServer.takeRequest();
        mlServer.takeRequest();

        assertThat(mfaChallengeRepo.findByChallengeId(challengeId).orElseThrow().getVerificationAttempts())
                .isEqualTo(1);

        // Failed MFA attempt must increment discrete failedMfaAttempts24h without inflating password failures
        var mfaSummary = historicalFeatureService.extractHistoricalFeatureSummary(publicId, Instant.now());
        assertThat(mfaSummary.failedAttempts24h()).isEqualTo(3);
        assertThat(mfaSummary.failedMfaAttempts24h()).isEqualTo(1);

        // Valid MFA code completes login, issues JWT, consumes challenge, and records authenticated login
        enqueueHealthyMl();
        enqueuePrediction(0.42, 0.55, false);
        MvcResult verifyOkRes = mockMvc.perform(post("/api/auth/mfa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "challengeId", challengeId,
                                "code", otpCode,
                                "deviceId", "DEV-MFA-TEST",
                                "deviceName", "Chrome on Windows",
                                "browser", "Chrome",
                                "operatingSystem", "Windows",
                                "loginAttemptId", "mfa-verify-ok-" + System.nanoTime()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AUTHENTICATED"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email))
                .andReturn();

        mlServer.takeRequest();
        RecordedRequest mfaSuccessMlReq = mlServer.takeRequest();
        JsonNode mfaSuccessMlBody = objectMapper.readTree(mfaSuccessMlReq.getBody().readUtf8());
        assertThat(mfaSuccessMlBody.get("mfa_success").asInt()).isEqualTo(1);
        assertThat(mfaSuccessMlBody.get("failed_login_attempts").asInt()).isEqualTo(3);
        assertThat(mfaSuccessMlBody.get("failed_mfa_attempts_24h").asInt()).isEqualTo(1);

        String issuedToken = objectMapper.readTree(verifyOkRes.getResponse().getContentAsString())
                .get("token").asText();
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + issuedToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(publicId));

        assertThat(mfaChallengeRepo.findByChallengeId(challengeId).orElseThrow().isConsumed()).isTrue();

        // Replaying consumed challenge is rejected
        mockMvc.perform(post("/api/auth/mfa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "challengeId", challengeId,
                                "code", otpCode
                        ))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("MFA_CHALLENGE_EXPIRED"));

        // Subsequent clean login succeeds immediately without re-triggering MFA
        enqueueHealthyMl();
        enqueuePrediction(0.09, 0.55, false);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password,
                                "deviceId", "DEV-MFA-TEST",
                                "loginAttemptId", "mfa-next-clean-" + System.nanoTime()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AUTHENTICATED"))
                .andExpect(jsonPath("$.token").isNotEmpty());
        mlServer.takeRequest();
        mlServer.takeRequest();
    }

    @Test
    void scoreBetweenOldAndNewThresholdTriggersGenuineIncidentAlert() throws Exception {
        String email = "threshold-0575-" + System.nanoTime() + "@example.com";
        String password = "ThresholdPass123!";

        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Threshold Tester",
                                "email", email,
                                "password", password
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String userToken = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("token").asText();

        enqueueHealthyMl();
        mockMvc.perform(get("/api/settings")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configuredRiskThreshold").value(0.57));
        mlServer.takeRequest();

        // Even when Python ML still reports its legacy bundle threshold 0.60 and account_threshold_crossed=false,
        // Java's configured 0.57 threshold evaluates score=0.585 as crossed=true and generates a real incident alert.
        enqueueHealthyMl();
        mlServer.enqueue(new MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""
                    {
                      "account_id": "ACC",
                      "event_id": "EVT",
                      "model": "Temporal Random Forest",
                      "model_version": "3.1.0",
                      "prediction_type": "event_level_temporal",
                      "event_model_score": 0.585,
                      "event_score_interpretation": "Uncalibrated Random Forest class-1 score, not a calibrated probability of fraud.",
                      "account_risk_score": 0.585,
                      "account_threshold": 0.60,
                      "account_threshold_crossed": false,
                      "account_assessment_scope": "Current event and previously supplied event scores only.",
                      "historical_features": {
                        "failed_attempts_previous_24h": 0,
                        "failed_attempts_previous_72h": 0,
                        "recovery_changes_previous_7d": 0,
                        "password_resets_previous_7d": 0,
                        "profile_changes_previous_7d": 0,
                        "events_previous_24h": 0,
                        "events_previous_7d": 0
                      },
                      "calculated_features": {"hour": 14},
                      "observed_signals": {"new_device": true, "new_country": false, "mfa_failed": false, "failed_login_attempts": 0, "ip_risk_score": 0.2, "device_trust_score": 0.45},
                      "message": "Account risk score is below the configured threshold."
                    }
                    """));

        MvcResult eventRes = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("eventType", "login"),
                                Map.entry("loginSuccessful", false),
                                Map.entry("timestamp", Instant.now().minusSeconds(30).toString()),
                                Map.entry("deviceId", "DEV-THRESH-0575"),
                                Map.entry("deviceName", "Suspicious-Host"),
                                Map.entry("isNewDevice", true),
                                Map.entry("isNewCountry", false),
                                Map.entry("failedLoginAttempts", 3),
                                Map.entry("ipRiskScore", 0.6),
                                Map.entry("deviceTrustScore", 0.3),
                                Map.entry("geoVelocityKmh", 500.0),
                                Map.entry("mfaSuccess", false)
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assessment.accountThreshold").value(0.57))
                .andExpect(jsonPath("$.assessment.accountThresholdCrossed").value(true))
                .andExpect(jsonPath("$.assessment.riskLevel").value("HIGH"))
                .andReturn();

        mlServer.takeRequest();
        mlServer.takeRequest();

        String eventId = objectMapper.readTree(eventRes.getResponse().getContentAsString())
                .get("event").get("eventId").asText();
        var event = eventRepo.findByEventId(eventId).orElseThrow();
        var alert = alertRepo.findByEvent_Id(event.getId()).orElseThrow();
        assertThat(alert.isSimulated()).isFalse();
        assertThat(alert.getDescription()).contains("threshold 0.570");

        mockMvc.perform(get("/api/incidents")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].incidentId").value(alert.getAlertId()))
                .andExpect(jsonPath("$[0].simulated").value(false));
    }

    @Test
    void consecutiveHighRiskEventsCorrelateIntoSingleIncidentUntilResolved() throws Exception {
        String email = "corr-user-" + System.nanoTime() + "@example.com";
        String password = "CorrPass123!";

        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Correlation Tester",
                                "email", email,
                                "password", password
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String userToken = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("token").asText();

        // 1st high-risk event creates an active incident (score=0.63)
        enqueueHealthyMl();
        enqueuePrediction(0.63, 0.63, true);
        MvcResult res1 = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("eventType", "login"),
                                Map.entry("loginSuccessful", false),
                                Map.entry("timestamp", Instant.now().minusSeconds(120).toString()),
                                Map.entry("deviceId", "DEV-CORR-A"),
                                Map.entry("isNewDevice", true),
                                Map.entry("isNewCountry", false),
                                Map.entry("failedLoginAttempts", 3),
                                Map.entry("ipRiskScore", 0.7),
                                Map.entry("deviceTrustScore", 0.3),
                                Map.entry("geoVelocityKmh", 100.0),
                                Map.entry("mfaSuccess", false)
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        mlServer.takeRequest();
        mlServer.takeRequest();
        String eventId1 = objectMapper.readTree(res1.getResponse().getContentAsString())
                .get("event").get("eventId").asText();

        // 2nd consecutive high-risk event (score=0.88) correlates into the SAME incident
        enqueueHealthyMl();
        enqueuePrediction(0.88, 0.88, true);
        MvcResult res2 = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("eventType", "password_reset"),
                                Map.entry("timestamp", Instant.now().minusSeconds(60).toString()),
                                Map.entry("deviceId", "DEV-CORR-B"),
                                Map.entry("isNewDevice", true),
                                Map.entry("isNewCountry", true),
                                Map.entry("failedLoginAttempts", 4),
                                Map.entry("ipRiskScore", 0.9),
                                Map.entry("deviceTrustScore", 0.15),
                                Map.entry("geoVelocityKmh", 2400.0),
                                Map.entry("mfaSuccess", false)
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        mlServer.takeRequest();
        mlServer.takeRequest();
        String eventId2 = objectMapper.readTree(res2.getResponse().getContentAsString())
                .get("event").get("eventId").asText();

        // Only 1 alert and 1 incident exist, with eventCount=2 and peak riskScore=0.88
        mockMvc.perform(get("/api/alerts")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].riskScore").value(0.88))
                .andExpect(jsonPath("$[0].associatedEvents.length()").value(2));

        MvcResult incListRes = mockMvc.perform(get("/api/incidents")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].eventCount").value(2))
                .andExpect(jsonPath("$[0].maxAccountRiskScore").value(0.88))
                .andReturn();

        String incidentId = objectMapper.readTree(incListRes.getResponse().getContentAsString())
                .get(0).get("incidentId").asText();

        mockMvc.perform(get("/api/incidents/" + incidentId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventCount").value(2))
                .andExpect(jsonPath("$.correlatedEvents.length()").value(2))
                .andExpect(jsonPath("$.correlatedEvents[0].eventId").value(eventId2))
                .andExpect(jsonPath("$.correlatedEvents[1].eventId").value(eventId1));

        // Once admin resolves the incident, a subsequent high-risk event opens a new incident
        String adminToken = loginAsAdmin();
        mockMvc.perform(patch("/api/incidents/" + incidentId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"status":"RESOLVED","notes":"Resolved prior burst."}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        enqueueHealthyMl();
        enqueuePrediction(0.79, 0.88, true);
        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("eventType", "recovery_change"),
                                Map.entry("timestamp", Instant.now().minusSeconds(15).toString()),
                                Map.entry("deviceId", "DEV-CORR-C"),
                                Map.entry("isNewDevice", true),
                                Map.entry("isNewCountry", true),
                                Map.entry("failedLoginAttempts", 0),
                                Map.entry("ipRiskScore", 0.85),
                                Map.entry("deviceTrustScore", 0.2),
                                Map.entry("geoVelocityKmh", 1500.0),
                                Map.entry("mfaSuccess", false)
                        ))))
                .andExpect(status().isCreated());
        mlServer.takeRequest();
        mlServer.takeRequest();

        mockMvc.perform(get("/api/incidents")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void emailServiceDispatchesMfaEmailWhenSmtpHostIsConfigured() {
        List<SimpleMailMessage> sentMessages = new ArrayList<>();
        JavaMailSender fakeSender = (JavaMailSender) Proxy.newProxyInstance(
                JavaMailSender.class.getClassLoader(),
                new Class<?>[] { JavaMailSender.class },
                (proxy, method, args) -> {
                    if ("send".equals(method.getName()) && args != null && args.length == 1
                            && args[0] instanceof SimpleMailMessage msg) {
                        sentMessages.add(msg);
                        return null;
                    }
                    throw new UnsupportedOperationException("Unexpected method: " + method.getName());
                }
        );

        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> provider = (ObjectProvider<JavaMailSender>) Proxy.newProxyInstance(
                ObjectProvider.class.getClassLoader(),
                new Class<?>[] { ObjectProvider.class },
                (proxy, method, args) -> {
                    if ("getIfAvailable".equals(method.getName())) {
                        return fakeSender;
                    }
                    throw new UnsupportedOperationException("Unexpected method: " + method.getName());
                }
        );

        EmailService emailService = new EmailService(provider, trustTraceProperties, "smtp.example.com");
        emailService.sendMfaVerificationCode(
                "analyst@example.com",
                "MFA-MAIL-TEST",
                "482913",
                3,
                Instant.now().plusSeconds(300)
        );

        assertThat(sentMessages).hasSize(1);
        SimpleMailMessage dispatched = sentMessages.get(0);
        assertThat(dispatched.getTo()).containsExactly("analyst@example.com");
        assertThat(dispatched.getSubject()).contains("Verification Code");
        assertThat(dispatched.getText()).contains("482913").contains("MFA-MAIL-TEST");
    }

    @Test
    void corsPreflightAndRequestsAllowVercelFrontendAndConfiguredFrontendCorsUrl() throws Exception {
        var loginPreflight = mockMvc.perform(options("/api/auth/login")
                        .header("Origin", "https://trust-trace-eight.vercel.app")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://trust-trace-eight.vercel.app"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                .andReturn();

        assertThat(loginPreflight.getResponse().getHeader("Access-Control-Allow-Methods"))
                .contains("GET", "POST", "PUT", "DELETE", "OPTIONS");

        mockMvc.perform(options("/api/auth/me")
                        .header("Origin", "https://trust-trace-eight.vercel.app")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://trust-trace-eight.vercel.app"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        enqueueHealthyMl();
        enqueuePrediction(0.08, 0.08, false);
        var loginRes = mockMvc.perform(post("/api/auth/login")
                        .header("Origin", "https://trust-trace-eight.vercel.app")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "admin@trusttrace.local",
                                "password", "Admin@TrustTrace2026"
                        ))))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://trust-trace-eight.vercel.app"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                .andReturn();

        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("token").asText();
        mockMvc.perform(get("/api/auth/me")
                        .header("Origin", "https://trust-trace-eight.vercel.app")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://trust-trace-eight.vercel.app"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        var customConfig = new com.trusttrace.backend.config.WebMvcConfig(
                trustTraceProperties,
                " \"https://custom-app.example.com/\" , https://staging.example.com "
        );
        assertThat(customConfig.resolveAllowedOriginPatterns())
                .contains(
                        "https://custom-app.example.com",
                        "https://staging.example.com",
                        "https://trust-trace-eight.vercel.app"
                );
    }
}
