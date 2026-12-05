# TrustTrace — Missing Java Spring Boot Backend API Contract

This workspace currently contains `ml-engine/` (Python FastAPI service) and `frontend/` (React + TypeScript + Vite). No Java Spring Boot source files exist in this repository yet.

In accordance with the TrustTrace architecture rules:
- **The frontend communicates exclusively with Java Spring Boot REST APIs (`/api/*`)**.
- **The browser never calls the Python `ml-engine` directly**.
- **No metrics, scores, or prediction results are hardcoded or simulated client-side**.

Every endpoint below is referenced in `frontend/src/services/trustTraceApi.ts` and must be implemented in the Java Spring Boot backend before live data and ML predictions appear.

---

## 1. Authentication & Session Endpoints

| Method | Path | Purpose | Status Codes |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/login` | Authenticate operator (`{ email, password }`) and return `{ token?, expiresAt?, user }`. | `200`, `401` |
| `POST` | `/api/auth/register` | Register operator (`{ fullName, email, password, organization? }`). | `200`/`201`, `400`, `409` |
| `GET` | `/api/auth/me` | Return current `UserProfile` for active session/JWT. | `200`, `401` |
| `POST` | `/api/auth/logout` | Invalidate current session/token. | `204` |
| `POST` | `/api/auth/logout-all` | Revoke all active sessions for current user. | `204`, `401` |

---

## 2. System Health

| Method | Path | Purpose |
| :--- | :--- | :--- |
| `GET` | `/api/system/health` | Java calls Python `GET /health` and returns `{ javaBackendReachable, mlEngineHealthy, identityModelVersion, checkedAt, message }`. |

---

## 3. Overview Dashboard & Alerts

| Method | Path | Purpose |
| :--- | :--- | :--- |
| `GET` | `/api/dashboard/summary` | Returns `DashboardSummary`: `accountSecuritySummary`, `lastUpdatedAt`, `totalSecurityEvents`, `suspiciousEvents`, `activeAlerts`, `accountRiskStatus` (`LOW` \| `MEDIUM` \| `HIGH`), `averageAccountRiskScore`, `activitySeries`, `recentEvents`, `recentAlerts`. |
| `GET` | `/api/alerts` | Returns `SecurityAlert[]`. |
| `POST` | `/api/alerts/{alertId}/acknowledge` | Marks alert acknowledged and returns updated `SecurityAlert`. |

---

## 4. Identity Monitoring

| Method | Path | Purpose |
| :--- | :--- | :--- |
| `GET` | `/api/identity/events` | Supports query params `search`, `eventType`, `riskStatus`, `fromDate`, `toDate`, `sortBy`, `sortDir`, `page`, `pageSize`. Returns `PaginatedResponse<IdentityEventRecord>`. |
| `GET` | `/api/identity/events/{eventId}` | Returns detailed `IdentityEventRecord`. |

---

## 5. Threat Detection (ML Evaluation Inspection)

| Method | Path | Purpose |
| :--- | :--- | :--- |
| `GET` | `/api/threats/assessments` | Optional `?accountId=`. Returns `ThreatAssessment[]` persisted from Python `POST /identity/predict-event`. |
| `GET` | `/api/threats/events/{eventId}` | Returns `ThreatAssessment` for a single event. |

Java should map the response fields from `ml-engine/main.py` (`POST /identity/predict-event`) to `ThreatAssessment`:
- `account_id` → `accountId`
- `event_id` → `eventId`
- `model` → `model`
- `model_version` → `modelVersion`
- `prediction_type` → `predictionType`
- `event_model_score` → `eventModelScore`
- `event_score_interpretation` → `eventScoreInterpretation`
- `account_risk_score` → `accountRiskScore`
- `account_threshold` → `accountThreshold`
- `account_threshold_crossed` → `accountThresholdCrossed`
- `account_assessment_scope` → `accountAssessmentScope`
- `historical_features` → `historicalFeatures`
- `calculated_features` → `calculatedFeatures`
- `observed_signals` → `observedSignals`
- `message` → `message`
- Plus Java persistence timestamp → `predictionTimestamp`

---

## 6. Activity Monitoring

| Method | Path | Purpose |
| :--- | :--- | :--- |
| `GET` | `/api/activity/analytics?range=24h\|7d\|30d` | Returns `ActivityAnalytics` (`loginActivity`, `eventDistribution`, `deviceActivity`, `timeline`). |

---

## 7. Incident Center

| Method | Path | Purpose |
| :--- | :--- | :--- |
| `GET` | `/api/incidents` | Optional `?status=&severity=&search=`. Returns `IncidentRecord[]`. |
| `GET` | `/api/incidents/{incidentId}` | Returns full `IncidentRecord` including `correlatedEvents`. |
| `PATCH` | `/api/incidents/{incidentId}/status` | Body `{ status, notes? }` (`OPEN`, `INVESTIGATING`, `ESCALATED`, `RESOLVED`, `FALSE_POSITIVE`). Returns updated `IncidentRecord`. |

---

## 8. Simulation Lab (Java → Python ML Orchestration)

| Method | Path | Purpose |
| :--- | :--- | :--- |
| `POST` | `/api/simulations/run` | Accepts `SimulationRequest`, translates it into `IdentityEventRequest` (with `is_new_device`/`is_new_country`/`mfa_success` mapped to `0`/`1`), calls Python `POST /identity/predict-event`, persists the run, and returns `ThreatAssessment`. |
| `GET` | `/api/simulations/history` | Returns `SimulationHistoryItem[]`. |

---

## 9. Devices & Settings

| Method | Path | Purpose |
| :--- | :--- | :--- |
| `GET` | `/api/devices` | Returns `TrustedDevice[]`. |
| `PATCH` | `/api/devices/{deviceId}/trust` | Body `{ trusted: boolean }`. Returns updated `TrustedDevice`. |
| `DELETE` | `/api/devices/{deviceId}` | Revokes device (`204`). |
| `GET` | `/api/settings` | Returns `SecuritySettings`. |
| `PUT` | `/api/settings` | Updates `SecuritySettings` and returns saved state. |
