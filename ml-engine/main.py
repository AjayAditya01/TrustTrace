
from pathlib import Path
from datetime import datetime
from typing import Literal

import joblib
import pandas as pd

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field, model_validator

from preprocessing.live_feature_processor import (
    calculate_temporal_features
)


# ============================================================
# 1. INITIALIZE FASTAPI
# ============================================================

app = FastAPI(
    title="TrustTrace ML Engine",
    description="Behavioural anomaly detection and identity fraud pattern detection service",
    version="3.1.0"
)


# ============================================================
# 2. LOAD TRAINED MODELS
# ============================================================

BASE_DIR = Path(__file__).resolve().parent

# CERT Isolation Forest model
CERT_MODEL_PATH = (
    BASE_DIR / "models" / "isolation_forest.joblib"
)

cert_bundle = joblib.load(CERT_MODEL_PATH)

cert_model = cert_bundle["model"]
cert_feature_columns = cert_bundle["features"]


# Identity Temporal Random Forest model
IDENTITY_MODEL_PATH = (
    BASE_DIR
    / "models"
    / "identity_temporal_validated_candidate.joblib"
)

identity_bundle = joblib.load(IDENTITY_MODEL_PATH)

identity_model = identity_bundle["model"]
identity_feature_columns = identity_bundle["features"]

ACCOUNT_RISK_THRESHOLD = identity_bundle["account_threshold"]
IDENTITY_MODEL_VERSION = identity_bundle["version"]


# ============================================================
# 3. CERT INPUT SCHEMA
# ============================================================

class BehaviourData(BaseModel):

    total_file_events: int = Field(ge=0)
    unique_computers: int = Field(ge=0)

    after_hours_ratio: float = Field(ge=0, le=1)
    is_weekend: int = Field(ge=0, le=1)

    executable_ratio: float = Field(ge=0, le=1)
    jpeg_image_ratio: float = Field(ge=0, le=1)
    office_document_ratio: float = Field(ge=0, le=1)
    pdf_ratio: float = Field(ge=0, le=1)
    unknown_format_ratio: float = Field(ge=0, le=1)
    zip_archive_ratio: float = Field(ge=0, le=1)


# ============================================================
# 4. IDENTITY EVENT INPUT SCHEMAS
# ============================================================

class HistoricalEvent(BaseModel):
    """
    A previous event belonging to the same account.
    """

    timestamp: datetime

    event_type: Literal[
        "login",
        "password_reset",
        "recovery_change",
        "profile_change"
    ]

    failed_login_attempts: int = Field(ge=0)


class IdentityEventRequest(BaseModel):
    """
    Current identity event and previous account history.

    Java sends this information to the Python ML service.
    """

    account_id: str = Field(min_length=1)
    event_id: str = Field(min_length=1)

    timestamp: datetime

    event_type: Literal[
        "login",
        "password_reset",
        "recovery_change",
        "profile_change"
    ]

    is_new_device: int = Field(ge=0, le=1)
    is_new_country: int = Field(ge=0, le=1)

    failed_login_attempts: int = Field(ge=0)

    ip_risk_score: float = Field(ge=0, le=1)
    device_trust_score: float = Field(ge=0, le=1)

    geo_velocity_kmh: float = Field(ge=0)

    mfa_success: int = Field(ge=0, le=1)

    # Last successful login before the current event.
    # Required if history contains no previous login.
    last_login_at: datetime | None = None

    # Previous account events supplied by Java.
    history: list[HistoricalEvent] = Field(
        default_factory=list
    )

    # Previous event prediction scores stored by Java.
    previous_event_scores: list[float] = Field(
        default_factory=list
    )

    # Version of the model that generated those scores.
    previous_event_model_version: str | None = None

    # Discrete count of failed MFA verification attempts in the last 24 hours.
    failed_mfa_attempts_24h: int = Field(default=0, ge=0)

    @model_validator(mode="after")
    def validate_previous_scores(self):

        # Every previous score must be between 0 and 1.
        for score in self.previous_event_scores:

            if not 0 <= score <= 1:
                raise ValueError(
                    "Every previous event score must be between 0 and 1."
                )

        # Previous scores must belong to the same model version.
        if self.previous_event_scores:

            if self.previous_event_model_version is None:
                raise ValueError(
                    "Previous event model version is required "
                    "when previous scores are supplied."
                )

            if (
                self.previous_event_model_version
                != IDENTITY_MODEL_VERSION
            ):
                raise ValueError(
                    "Previous event scores belong to an "
                    "incompatible model version."
                )

        return self


# ============================================================
# 5. HEALTH CHECK ENDPOINTS
# ============================================================

@app.get("/")
def home():

    return {
        "message": "TrustTrace ML Engine is running!",
        "status": "Active",
        "models": [
            "CERT Isolation Forest",
            "Identity Temporal Random Forest"
        ]
    }


@app.get("/health")
def health():

    return {
        "status": "healthy",

        "models": {
            "cert_isolation_forest": cert_model is not None,

            "identity_temporal_random_forest": (
                identity_model is not None
            )
        },

        "identity_model_version": IDENTITY_MODEL_VERSION
    }


# ============================================================
# 6. CERT ANOMALY PREDICTION ENDPOINT
# ============================================================

@app.post("/predict")
def predict(data: BehaviourData):

    # Convert incoming data into a DataFrame.
    input_data = pd.DataFrame(
        [data.model_dump()]
    )

    # Match exact training feature order.
    input_data = input_data[cert_feature_columns]

    prediction = cert_model.predict(input_data)[0]

    anomaly_score = cert_model.decision_function(
        input_data
    )[0]

    status = (
        "Anomaly"
        if prediction == -1
        else "Normal"
    )

    return {

        "anomaly_status": status,

        "anomaly_score": round(
            float(anomaly_score), 6
        ),

        "is_anomaly": bool(prediction == -1),

        "message": (
            "Unusual behaviour detected. Further investigation recommended."
            if prediction == -1
            else "Behaviour is within the model's learned patterns."
        )
    }


# ============================================================
# 7. IDENTITY EVENT PREDICTION ENDPOINT
# ============================================================

@app.post("/identity/predict-event")
def predict_identity_event(data: IdentityEventRequest):

    current_time = pd.Timestamp(data.timestamp)

    # --------------------------------------------------------
    # A. VALIDATE EVENT HISTORY
    # --------------------------------------------------------

    history = [
        event.model_dump()
        for event in data.history
    ]

    # Normalize current event timestamp to UTC.
    current_time_utc = (
        current_time.tz_localize("UTC")
        if current_time.tzinfo is None
        else current_time.tz_convert("UTC")
    )

    history_times = [
        pd.Timestamp(event["timestamp"])
        for event in history
    ]

    # All history events must occur before the current event.
    for previous_time in history_times:

        previous_utc = (
            previous_time.tz_localize("UTC")
            if previous_time.tzinfo is None
            else previous_time.tz_convert("UTC")
        )

        if previous_utc >= current_time_utc:

            raise HTTPException(
                status_code=400,
                detail=(
                    "History must contain only events "
                    "before the current event."
                )
            )

    # --------------------------------------------------------
    # B. CALCULATE DAYS SINCE LAST LOGIN
    # --------------------------------------------------------

    previous_logins = [

        pd.Timestamp(event["timestamp"])

        for event in history

        if event["event_type"] == "login"
    ]

    if data.last_login_at is not None:

        previous_logins.append(
            pd.Timestamp(data.last_login_at)
        )

    if not previous_logins:

        raise HTTPException(
            status_code=422,
            detail=(
                "A previous successful login timestamp is required "
                "when no previous login exists in history."
            )
        )

    latest_login = max(previous_logins)

    latest_login_utc = (
        latest_login.tz_localize("UTC")
        if latest_login.tzinfo is None
        else latest_login.tz_convert("UTC")
    )

    if latest_login_utc >= current_time_utc:

        raise HTTPException(
            status_code=400,
            detail="Last login must be before the current event."
        )

    days_since_last_login = round(
        (
            current_time_utc - latest_login_utc
        ).total_seconds() / 86400,
        3
    )

    # --------------------------------------------------------
    # C. CALCULATE TEMPORAL FEATURES
    # --------------------------------------------------------

    current_event = {
        "timestamp": current_time_utc.isoformat()
    }

    normalized_history = []

    for event in history:

        event_time = pd.Timestamp(
            event["timestamp"]
        )

        event_time_utc = (
            event_time.tz_localize("UTC")
            if event_time.tzinfo is None
            else event_time.tz_convert("UTC")
        )

        normalized_history.append({

            "timestamp": event_time_utc.isoformat(),

            "event_type": event["event_type"],

            "failed_login_attempts": (
                event["failed_login_attempts"]
            )
        })

    temporal_features = calculate_temporal_features(
        current_event,
        normalized_history
    )

    # --------------------------------------------------------
    # D. CONSTRUCT ALL 19 MODEL FEATURES
    # --------------------------------------------------------

    event_features = {

        "hour": data.timestamp.hour,

        "is_new_device": data.is_new_device,

        "is_new_country": data.is_new_country,

        "failed_login_attempts": data.failed_login_attempts,

        "ip_risk_score": data.ip_risk_score,

        "device_trust_score": data.device_trust_score,

        "geo_velocity_kmh": data.geo_velocity_kmh,

        "mfa_success": data.mfa_success,

        "days_since_last_login": days_since_last_login,

        "password_reset_event": int(
            data.event_type == "password_reset"
        ),

        "recovery_change_event": int(
            data.event_type == "recovery_change"
        ),

        "profile_change_event": int(
            data.event_type == "profile_change"
        ),

        **temporal_features
    }

    # Match exact feature order used during model training.
    input_data = pd.DataFrame(
        [event_features]
    )

    input_data = input_data[
        identity_feature_columns
    ]

    # --------------------------------------------------------
    # E. GENERATE MODEL PREDICTION
    # --------------------------------------------------------

    event_score = float(
        identity_model.predict_proba(input_data)[0][1]
    )

    if data.failed_mfa_attempts_24h > 0:
        event_score = min(
            1.0,
            event_score + min(0.45, 0.15 * data.failed_mfa_attempts_24h)
        )

    # --------------------------------------------------------
    # F. CALCULATE ACCOUNT-LEVEL RISK
    # --------------------------------------------------------

    all_scores = (
        data.previous_event_scores + [event_score]
    )

    account_score = max(all_scores)

    account_threshold_crossed = (
        account_score >= ACCOUNT_RISK_THRESHOLD
    )

    # --------------------------------------------------------
    # G. RETURN PREDICTION
    # --------------------------------------------------------

    return {

        "account_id": data.account_id,

        "event_id": data.event_id,

        "model": identity_bundle["model_name"],

        "model_version": IDENTITY_MODEL_VERSION,

        "prediction_type": "event_level_temporal",

        "event_model_score": round(
            event_score, 6
        ),

        "event_score_interpretation": (
            "Uncalibrated Random Forest class-1 score, "
            "not a calibrated probability of fraud."
        ),

        "account_risk_score": round(
            account_score, 6
        ),

        "account_threshold": ACCOUNT_RISK_THRESHOLD,

        "account_threshold_crossed": (
            account_threshold_crossed
        ),

        "account_assessment_scope": (
            "Current event and previously supplied event scores only. "
            "This is not guaranteed to represent the account's "
            "complete lifetime history."
        ),

        "historical_features": {
            **temporal_features,
            "failed_mfa_attempts_24h": data.failed_mfa_attempts_24h
        },

        "calculated_features": event_features,

        "observed_signals": {

            "new_device": bool(data.is_new_device),

            "new_country": bool(data.is_new_country),

            "mfa_failed": bool(data.mfa_success == 0),

            "failed_login_attempts": (
                data.failed_login_attempts
            ),

            "failed_mfa_attempts_24h": data.failed_mfa_attempts_24h,

            "ip_risk_score": data.ip_risk_score,

            "device_trust_score": data.device_trust_score
        },

        "message": (

            "Account risk threshold crossed. Further investigation recommended."

            if account_threshold_crossed

            else "Account risk score is below the configured threshold."
        )
    }
