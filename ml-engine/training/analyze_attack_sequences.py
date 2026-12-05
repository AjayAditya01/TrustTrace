
from pathlib import Path
import pandas as pd

BASE_DIR = Path(__file__).resolve().parents[1]

DATA_PATH = (
    BASE_DIR / "dataset" / "processed" /
    "identity_temporal_features.csv"
)

df = pd.read_csv(DATA_PATH)
df["timestamp"] = pd.to_datetime(df["timestamp"])

print("\n======================================")
print(" ATTACK SEQUENCE ANALYSIS")
print("======================================")

# Sort events chronologically within each account
df = df.sort_values(["account_id", "timestamp"])

# Calculate whether an account experienced a password reset
# followed by a recovery change within 48 hours.
df["previous_password_reset_time"] = (
    df["timestamp"]
    .where(df["event_type"] == "password_reset")
    .groupby(df["account_id"])
    .ffill()
)

df["hours_since_password_reset"] = (
    df["timestamp"] - df["previous_password_reset_time"]
).dt.total_seconds() / 3600

df["reset_then_recovery"] = (
    (df["event_type"] == "recovery_change") &
    (df["hours_since_password_reset"].between(0, 48))
).astype(int)

# Calculate whether recovery change is followed by profile change
df["previous_recovery_time"] = (
    df["timestamp"]
    .where(df["event_type"] == "recovery_change")
    .groupby(df["account_id"])
    .ffill()
)

df["hours_since_recovery"] = (
    df["timestamp"] - df["previous_recovery_time"]
).dt.total_seconds() / 3600

df["recovery_then_profile"] = (
    (df["event_type"] == "profile_change") &
    (df["hours_since_recovery"].between(0, 48))
).astype(int)

# Display event-level pattern counts by scenario
patterns = df.groupby("scenario").agg(
    password_reset_then_recovery=("reset_then_recovery", "sum"),
    recovery_then_profile=("recovery_then_profile", "sum"),
    total_events=("event_id", "count")
)

print("\nSequence patterns by scenario:")
print(patterns.to_string())

# Account-level summary
account_patterns = df.groupby("account_id").agg(
    scenario=("scenario", "first"),
    has_reset_recovery=("reset_then_recovery", "max"),
    has_recovery_profile=("recovery_then_profile", "max")
)

print("\nAccounts with password reset -> recovery change:")
print(
    account_patterns.groupby("scenario")[
        "has_reset_recovery"
    ].agg(["sum", "count"])
)

print("\nAccounts with recovery change -> profile change:")
print(
    account_patterns.groupby("scenario")[
        "has_recovery_profile"
    ].agg(["sum", "count"])
)

print("\nSequence analysis completed!")
