
import pytest

from fastapi.testclient import TestClient
from main import app

client = TestClient(app)


def make_event():

    return {
        "account_id": "TEST_USER_001",
        "event_id": "TEST_EVENT_001",
        "timestamp": "2026-11-22T12:30:00",
        "event_type": "login",
        "is_new_device": 1,
        "is_new_country": 1,
        "failed_login_attempts": 8,
        "ip_risk_score": 0.85,
        "device_trust_score": 0.20,
        "geo_velocity_kmh": 2500,
        "mfa_success": 0,
        "last_login_at": "2026-11-21T10:00:00",
        "history": [
            {
                "timestamp": "2026-11-21T10:00:00",
                "event_type": "login",
                "failed_login_attempts": 0
            },
            {
                "timestamp": "2026-11-21T11:00:00",
                "event_type": "password_reset",
                "failed_login_attempts": 1
            }
        ],
        "previous_event_scores": []
    }


# ============================================================
# 1. HEALTH CHECK
# ============================================================

def test_health_endpoint():

    response = client.get("/health")

    assert response.status_code == 200

    result = response.json()

    assert result["models"]["cert_isolation_forest"] is True

    assert result["models"]["identity_temporal_random_forest"] is True


# ============================================================
# 2. IDENTITY PREDICTION
# ============================================================

def test_identity_prediction():

    response = client.post(
        "/identity/predict-event",
        json=make_event()
    )

    assert response.status_code == 200

    result = response.json()

    assert result["model_version"] == "3.1.0"

    assert 0 <= result["event_model_score"] <= 1

    assert len(result["calculated_features"]) == 19


# ============================================================
# 3. TEMPORAL FEATURE CALCULATION
# ============================================================

def test_temporal_features():

    response = client.post(
        "/identity/predict-event",
        json=make_event()
    )

    result = response.json()

    assert result["historical_features"][
        "password_resets_previous_7d"
    ] == 1

    assert result["historical_features"][
        "events_previous_7d"
    ] == 2


# ============================================================
# 4. FUTURE HISTORY VALIDATION
# ============================================================

def test_future_history_rejected():

    data = make_event()

    data["history"].append({
        "timestamp": "2026-11-23T10:00:00",
        "event_type": "login",
        "failed_login_attempts": 0
    })

    response = client.post(
        "/identity/predict-event",
        json=data
    )

    assert response.status_code == 400


# ============================================================
# 5. MISSING LOGIN VALIDATION
# ============================================================

def test_missing_login_rejected():

    data = make_event()

    data["history"] = [
        {
            "timestamp": "2026-11-21T11:00:00",
            "event_type": "password_reset",
            "failed_login_attempts": 0
        }
    ]

    data["last_login_at"] = None

    response = client.post(
        "/identity/predict-event",
        json=data
    )

    assert response.status_code == 422


# ============================================================
# 6. INVALID RISK SCORE VALIDATION
# ============================================================

def test_invalid_risk_score_rejected():

    data = make_event()

    data["ip_risk_score"] = 1.5

    response = client.post(
        "/identity/predict-event",
        json=data
    )

    assert response.status_code == 422


# ============================================================
# 7. ACCOUNT RISK AGGREGATION
# ============================================================

def test_account_risk_aggregation():

    data = make_event()

    data["previous_event_scores"] = [0.85, 0.20]

    data["previous_event_model_version"] = "3.1.0"

    response = client.post(
        "/identity/predict-event",
        json=data
    )

    assert response.status_code == 200

    result = response.json()

    assert result["account_risk_score"] == 0.85

    assert result["account_threshold_crossed"] is True


# ============================================================
# 8. PREVIOUS SCORE ABOVE 1 MUST BE REJECTED
# ============================================================

def test_previous_score_above_one_rejected():

    data = make_event()

    data["previous_event_scores"] = [1.5]

    data["previous_event_model_version"] = "3.1.0"

    response = client.post(
        "/identity/predict-event",
        json=data
    )

    assert response.status_code == 422


# ============================================================
# 9. PREVIOUS SCORE BELOW 0 MUST BE REJECTED
# ============================================================

def test_previous_score_below_zero_rejected():

    data = make_event()

    data["previous_event_scores"] = [-0.2]

    data["previous_event_model_version"] = "3.1.0"

    response = client.post(
        "/identity/predict-event",
        json=data
    )

    assert response.status_code == 422


# ============================================================
# 10. INCOMPATIBLE MODEL VERSION MUST BE REJECTED
# ============================================================

def test_incompatible_model_version_rejected():

    data = make_event()

    data["previous_event_scores"] = [0.85, 0.20]

    data["previous_event_model_version"] = "2.0.0"

    response = client.post(
        "/identity/predict-event",
        json=data
    )

    assert response.status_code == 422


# ============================================================
# 11. FAILED MFA ATTEMPTS (24H) ELEVATES RISK WITHOUT BREAKING FEATURE VECTOR
# ============================================================

def test_failed_mfa_attempts_24h_elevates_risk():

    baseline = make_event()
    baseline["failed_login_attempts"] = 0
    baseline["failed_mfa_attempts_24h"] = 0
    baseline["is_new_device"] = 0
    baseline["is_new_country"] = 0
    baseline["ip_risk_score"] = 0.1
    baseline["device_trust_score"] = 0.9
    baseline["geo_velocity_kmh"] = 0
    baseline["mfa_success"] = 1

    res_base = client.post("/identity/predict-event", json=baseline)
    assert res_base.status_code == 200
    base_json = res_base.json()
    assert len(base_json["calculated_features"]) == 19
    assert base_json["historical_features"]["failed_mfa_attempts_24h"] == 0

    elevated = dict(baseline)
    elevated["failed_mfa_attempts_24h"] = 3

    res_mfa = client.post("/identity/predict-event", json=elevated)
    assert res_mfa.status_code == 200
    mfa_json = res_mfa.json()
    assert len(mfa_json["calculated_features"]) == 19
    assert mfa_json["historical_features"]["failed_mfa_attempts_24h"] == 3
    assert mfa_json["observed_signals"]["failed_mfa_attempts_24h"] == 3
    assert mfa_json["event_model_score"] > base_json["event_model_score"]


