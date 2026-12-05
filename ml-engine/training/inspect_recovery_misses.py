
from pathlib import Path
import pandas as pd

BASE_DIR = Path(__file__).resolve().parents[1]

DATA_PATH = (
    BASE_DIR / "dataset" / "processed" /
    "identity_temporal_features.csv"
)

PREDICTIONS_PATH = (
    BASE_DIR / "evaluation" /
    "identity_temporal_test_predictions.csv"
)

df = pd.read_csv(DATA_PATH)
predictions = pd.read_csv(PREDICTIONS_PATH)

# Find recovery takeover events that the model missed
missed = predictions[
    (predictions["scenario"] == "recovery_takeover") &
    (predictions["is_suspicious"] == 1) &
    (predictions["predicted"] == 0)
]

print("\n======================================")
print(" RECOVERY TAKEOVER INVESTIGATION")
print("======================================")

print("\nMissed recovery events:", len(missed))

# Join predictions with their original feature values
details = missed.merge(
    df,
    on=["event_id", "account_id", "event_type",
        "scenario", "is_suspicious"],
    how="left"
)

inspect_columns = [
    "account_id",
    "event_type",
    "risk_score",
    "is_new_device",
    "is_new_country",
    "failed_login_attempts",
    "ip_risk_score",
    "device_trust_score",
    "mfa_success",
    "recovery_change_event",
    "profile_change_event",
    "failed_attempts_previous_24h",
    "failed_attempts_previous_72h",
    "recovery_changes_previous_7d",
    "password_resets_previous_7d",
    "events_previous_24h",
    "events_previous_7d"
]

print("\nMissed recovery takeover feature values:")
print(
    details[inspect_columns].to_string(index=False)
)

print("\nAverage feature values:")
numeric_columns = [
    col for col in inspect_columns
    if col not in ["account_id", "event_type"]
]

print(details[numeric_columns].mean(numeric_only=True))

print("\nInvestigation completed!")
