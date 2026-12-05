
import pandas as pd
import numpy as np
from pathlib import Path

# ==========================================
# TRUSTTRACE TEMPORAL FEATURES V2
# ==========================================

BASE_DIR = Path(__file__).resolve().parent

INPUT_PATH = (
    BASE_DIR
    / "dataset"
    / "synthetic"
    / "identity_events.csv"
)

OUTPUT_PATH = (
    BASE_DIR
    / "dataset"
    / "processed"
    / "identity_temporal_features.csv"
)

print("Loading identity events...")

df = pd.read_csv(INPUT_PATH)

df["timestamp"] = pd.to_datetime(df["timestamp"])

df = df.sort_values(
    ["account_id", "timestamp"]
).reset_index(drop=True)


# ==========================================
# PREVIOUS WINDOW COUNT
# ==========================================

def previous_window_sum(group, column, hours):

    timestamps = group["timestamp"].to_numpy(
        dtype="datetime64[ns]"
    )

    values = group[column].to_numpy(dtype=float)

    result = []

    for i, current_time in enumerate(timestamps):

        window_start = (
            current_time
            - np.timedelta64(hours, "h")
        )

        start_index = np.searchsorted(
            timestamps[:i],
            window_start,
            side="left"
        )

        result.append(
            int(values[start_index:i].sum())
        )

    return result


# ==========================================
# CREATE EVENT COUNT
# ==========================================

df["event_count"] = 1

# Recreate event indicators from event_type

df["password_reset_event"] = (
    df["event_type"] == "password_reset"
).astype(int)

df["recovery_change_event"] = (
    df["event_type"] == "recovery_change"
).astype(int)

df["profile_change_event"] = (
    df["event_type"] == "profile_change"
).astype(int)

# ==========================================
# INITIALIZE FEATURES
# ==========================================

temporal_columns = [
    "failed_attempts_previous_24h",
    "failed_attempts_previous_72h",
    "recovery_changes_previous_7d",
    "password_resets_previous_7d",
    "profile_changes_previous_7d",
    "events_previous_24h",
    "events_previous_7d"
]

for column in temporal_columns:
    df[column] = 0


# ==========================================
# CALCULATE HISTORICAL FEATURES
# ==========================================

print("Calculating historical activity...")

for account_id, group in df.groupby(
    "account_id",
    sort=False
):

    idx = group.index

    calculations = {

        "failed_attempts_previous_24h": (
            "failed_login_attempts", 24
        ),

        "failed_attempts_previous_72h": (
            "failed_login_attempts", 72
        ),

        "recovery_changes_previous_7d": (
            "recovery_change_event", 168
        ),

        "password_resets_previous_7d": (
            "password_reset_event", 168
        ),

        "profile_changes_previous_7d": (
            "profile_change_event", 168
        ),

        "events_previous_24h": (
            "event_count", 24
        ),

        "events_previous_7d": (
            "event_count", 168
        )

    }

    for target, (source, window) in calculations.items():

        df.loc[idx, target] = previous_window_sum(
            group,
            source,
            window
        )


# ==========================================
# VALIDATION
# ==========================================

print("Validating temporal features...")

assert not df[temporal_columns].isnull().any().any()

assert (
    df["failed_attempts_previous_24h"]
    <= df["failed_attempts_previous_72h"]
).all()

assert (
    df["events_previous_24h"]
    <= df["events_previous_7d"]
).all()

assert (
    df[temporal_columns] >= 0
).all().all()


# ==========================================
# SAVE DATASET
# ==========================================

df.to_csv(
    OUTPUT_PATH,
    index=False
)

print("\n======================================")
print(" TEMPORAL FEATURE SUMMARY V2")
print("======================================")

print("Total events:", len(df))
print("Unique accounts:", df["account_id"].nunique())

print("\nFeature averages:")

print(
    df[temporal_columns]
    .mean()
    .round(4)
    .to_string()
)

print("\nMaximum values:")

print(
    df[temporal_columns]
    .max()
    .to_string()
)

print("\nMissing values:", df[temporal_columns].isnull().sum().sum())

print("\nSaved to:")
print(OUTPUT_PATH)

print("\nTemporal feature engineering completed!")
