
import pandas as pd
from pathlib import Path

# ==========================================
# TRUSTTRACE IDENTITY FEATURE ENGINEERING V2
# ==========================================

BASE_DIR = Path(__file__).resolve().parent

INPUT_PATH = (
    BASE_DIR
    / "dataset"
    / "synthetic"
    / "identity_events.csv"
)

OUTPUT_DIR = BASE_DIR / "dataset" / "processed"
OUTPUT_DIR.mkdir(parents=True, exist_ok=True)

EVENT_OUTPUT = OUTPUT_DIR / "identity_event_features.csv"

print("Loading identity events...")

df = pd.read_csv(INPUT_PATH)

df["timestamp"] = pd.to_datetime(df["timestamp"])

df = df.sort_values(
    ["account_id", "timestamp"]
).reset_index(drop=True)

# ==========================================
# EVENT TYPE FEATURES
# ==========================================

print("Creating event type features...")

event_types = [
    "login",
    "password_reset",
    "recovery_change",
    "profile_change"
]

for event_type in event_types:

    column_name = f"is_{event_type}"

    df[column_name] = (
        df["event_type"] == event_type
    ).astype(int)

# ==========================================
# TIME FEATURES
# ==========================================

print("Creating time features...")

df["is_night"] = (
    (df["hour"] < 6) | (df["hour"] >= 23)
).astype(int)

df["is_weekend"] = (
    df["timestamp"].dt.dayofweek >= 5
).astype(int)

# ==========================================
# PREVIOUS EVENT FEATURES
# ==========================================

print("Creating historical activity features...")

df["previous_event_timestamp"] = (
    df.groupby("account_id")["timestamp"].shift(1)
)

df["hours_since_previous_event"] = (
    df["timestamp"] - df["previous_event_timestamp"]
).dt.total_seconds() / 3600

df["hours_since_previous_event"] = (
    df["hours_since_previous_event"].fillna(0)
)

# ==========================================
# VALIDATION
# ==========================================

print("Validating feature dataset...")

# Do not use these as model input features.
# They remain available for labels and evaluation.

excluded_columns = [
    "event_id",
    "account_id",
    "timestamp",
    "event_type",
    "scenario",
    "is_suspicious",
    "previous_event_timestamp"
]

feature_columns = [
    column for column in df.columns
    if column not in excluded_columns
]

# Check for missing values in model features.

missing_values = df[feature_columns].isnull().sum()

if missing_values.sum() > 0:
    print("\nMissing values found:")
    print(missing_values[missing_values > 0])
    raise ValueError("Feature dataset contains missing values.")

# Check that labels are present.

if df["is_suspicious"].isnull().any():
    raise ValueError("Suspicious labels contain missing values.")

# ==========================================
# SAVE EVENT-LEVEL DATASET
# ==========================================

df.to_csv(
    EVENT_OUTPUT,
    index=False
)

print("\n======================================")
print(" TRUSTTRACE FEATURE ENGINEERING V2")
print("======================================")

print("Total event rows:", len(df))

print("Unique accounts:", df["account_id"].nunique())

print("Model feature count:", len(feature_columns))

print("\nSuspicious event distribution:")

print(
    df["is_suspicious"].value_counts().rename(
        index={
            0: "Normal",
            1: "Suspicious"
        }
    )
)

print("\nModel features:")

for feature in feature_columns:
    print("-", feature)

print("\nMissing values:", df[feature_columns].isnull().sum().sum())

print("\nSaved to:")
print(EVENT_OUTPUT)

print("\nFeature engineering completed!")
