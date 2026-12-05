
import pandas as pd
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = (
    BASE_DIR / "dataset" /
    "processed" / "identity_account_features.csv"
)

df = pd.read_csv(DATA_PATH)

feature_columns = [
    "total_events",
    "is_login",
    "is_password_reset",
    "is_recovery_change",
    "is_profile_change",
    "is_new_device",
    "is_new_country",
    "failed_attempts_24h",
    "password_reset_24h",
    "recovery_change_24h",
    "profile_change_24h",
    "ip_risk_score",
    "device_trust_score",
    "geo_velocity_kmh",
    "sessions_24h",
    "mfa_success",
    "days_since_last_login",
    "is_night"
]

print("\n======================================")
print(" IDENTITY FEATURE LEAKAGE INSPECTION")
print("======================================")

# Compare average feature values by class

comparison = df.groupby(
    "is_suspicious_account"
)[feature_columns].mean().T

comparison.columns = [
    "Normal accounts",
    "Suspicious accounts"
]

comparison["Difference"] = (
    comparison["Suspicious accounts"] -
    comparison["Normal accounts"]
)

print("\nFeature comparison:")
print(comparison.round(4).to_string())

print("\n======================================")
print(" FEATURE CORRELATION WITH LABEL")
print("======================================")

correlations = df[
    feature_columns + ["is_suspicious_account"]
].corr(numeric_only=True)

label_correlations = correlations[
    "is_suspicious_account"
].drop("is_suspicious_account")

label_correlations = label_correlations.sort_values(
    ascending=False,
    key=lambda x: x.abs()
)

print(label_correlations.round(4).to_string())

print("\nInspection completed!")
