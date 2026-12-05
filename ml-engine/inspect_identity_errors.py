
import pandas as pd
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = (
    BASE_DIR
    / "evaluation"
    / "identity_event_test_predictions.csv"
)

df = pd.read_csv(DATA_PATH)

# ==========================================
# IDENTIFY PREDICTION ERRORS
# ==========================================

false_positives = df[
    (df["is_suspicious"] == 0) &
    (df["predicted_suspicious"] == 1)
]

false_negatives = df[
    (df["is_suspicious"] == 1) &
    (df["predicted_suspicious"] == 0)
]

true_positives = df[
    (df["is_suspicious"] == 1) &
    (df["predicted_suspicious"] == 1)
]

print("\n======================================")
print(" TRUSTTRACE ERROR ANALYSIS")
print("======================================")

print("\nFalse positives:", len(false_positives))
print("False negatives:", len(false_negatives))
print("True positives:", len(true_positives))

# ==========================================
# FALSE POSITIVE ANALYSIS
# ==========================================

print("\n========== FALSE POSITIVES ==========")

if len(false_positives) > 0:

    print("\nEvent type distribution:")

    print(
        false_positives["event_type"]
        .value_counts()
        .to_string()
    )

    print("\nAccount distribution:")

    print(
        false_positives["account_id"]
        .value_counts()
        .head(10)
        .to_string()
    )

    print("\nHighest suspicious scores:")

    print(
        false_positives.sort_values(
            "suspicious_score",
            ascending=False
        )[
            [
                "account_id",
                "timestamp",
                "event_type",
                "suspicious_score"
            ]
        ].head(10).to_string(index=False)
    )

# ==========================================
# FALSE NEGATIVE ANALYSIS
# ==========================================

print("\n========== FALSE NEGATIVES ==========")

if len(false_negatives) > 0:

    print("\nMissed attack scenarios:")

    print(
        false_negatives["scenario"]
        .value_counts()
        .to_string()
    )

    print("\nMissed event types:")

    print(
        false_negatives["event_type"]
        .value_counts()
        .to_string()
    )

    print("\nMissed events and their scores:")

    print(
        false_negatives[
            [
                "account_id",
                "timestamp",
                "event_type",
                "scenario",
                "suspicious_score"
            ]
        ].to_string(index=False)
    )

# ==========================================
# SCORE DISTRIBUTION
# ==========================================

print("\n========== SCORE DISTRIBUTION ==========")

print(
    df.groupby("is_suspicious")["suspicious_score"]
    .agg(["count", "mean", "min", "max"])
    .round(4)
    .to_string()
)

print("\nError analysis completed!")
