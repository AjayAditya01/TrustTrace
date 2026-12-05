
from pathlib import Path
import pandas as pd

BASE_DIR = Path(__file__).resolve().parents[1]

DATA_PATH = (
    BASE_DIR / "dataset" / "processed" /
    "identity_temporal_features.csv"
)

df = pd.read_csv(DATA_PATH)
df["timestamp"] = pd.to_datetime(df["timestamp"])

df = df.sort_values(["account_id", "timestamp"]).copy()

# Identify the previous password reset
df["previous_password_reset"] = (
    df["timestamp"]
    .where(df["event_type"] == "password_reset")
    .groupby(df["account_id"])
    .ffill()
)

df["hours_since_reset"] = (
    df["timestamp"] - df["previous_password_reset"]
).dt.total_seconds() / 3600

df["reset_recovery"] = (
    (df["event_type"] == "recovery_change") &
    df["hours_since_reset"].between(0, 48)
).astype(int)

# Identify the previous recovery change
df["previous_recovery"] = (
    df["timestamp"]
    .where(df["event_type"] == "recovery_change")
    .groupby(df["account_id"])
    .ffill()
)

df["hours_since_recovery"] = (
    df["timestamp"] - df["previous_recovery"]
).dt.total_seconds() / 3600

df["recovery_profile"] = (
    (df["event_type"] == "profile_change") &
    df["hours_since_recovery"].between(0, 48)
).astype(int)

# Account-level patterns
account_summary = df.groupby("account_id").agg(
    has_reset_recovery=("reset_recovery", "max"),
    has_recovery_profile=("recovery_profile", "max"),
    has_suspicious_event=("is_suspicious", "max")
)

# Scenario is assigned at account level from the suspicious events
account_scenarios = (
    df[df["is_suspicious"] == 1]
    .groupby("account_id")["scenario"]
    .first()
)

account_summary = account_summary.join(
    account_scenarios.rename("attack_scenario")
)

account_summary["group"] = (
    account_summary["attack_scenario"]
    .fillna("normal")
)

print("\n======================================")
print(" VALIDATED SEQUENCE STATISTICS")
print("======================================")

for group, subset in account_summary.groupby("group"):

    total = len(subset)

    reset_recovery = int(subset["has_reset_recovery"].sum())
    recovery_profile = int(subset["has_recovery_profile"].sum())

    print(f"\nScenario: {group}")
    print("Accounts:", total)

    print(
        "Accounts with reset -> recovery:",
        reset_recovery,
        f"({reset_recovery / total * 100:.2f}%)"
    )

    print(
        "Accounts with recovery -> profile:",
        recovery_profile,
        f"({recovery_profile / total * 100:.2f}%)"
    )

print("\nValidation completed!")
