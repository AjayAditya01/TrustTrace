
from pathlib import Path
import pandas as pd

BASE_DIR = Path(__file__).resolve().parents[1]

PREDICTIONS_PATH = (
    BASE_DIR / "evaluation" /
    "identity_temporal_test_predictions.csv"
)

df = pd.read_csv(PREDICTIONS_PATH)

false_positives = df[
    (df["is_suspicious"] == 0) &
    (df["predicted"] == 1)
]

false_negatives = df[
    (df["is_suspicious"] == 1) &
    (df["predicted"] == 0)
]

true_positives = df[
    (df["is_suspicious"] == 1) &
    (df["predicted"] == 1)
]

print("\n======================================")
print(" TEMPORAL MODEL ERROR ANALYSIS")
print("======================================")

print("\nOverall counts:")
print("False positives:", len(false_positives))
print("False negatives:", len(false_negatives))
print("True positives:", len(true_positives))

print("\nFalse positives by event type:")
print(false_positives["event_type"].value_counts())

print("\nFalse negatives by event type:")
print(false_negatives["event_type"].value_counts())

print("\nFalse negatives by attack scenario:")
print(false_negatives["scenario"].value_counts())

print("\nFalse positives by scenario:")
print(false_positives["scenario"].value_counts())

print("\nMissed suspicious events:")
print(
    false_negatives[
        ["account_id", "event_type", "scenario", "risk_score"]
    ].to_string(index=False)
)

print("\nHighest-risk false positives:")
print(
    false_positives.sort_values(
        "risk_score", ascending=False
    )[
        ["account_id", "event_type", "scenario", "risk_score"]
    ].head(10).to_string(index=False)
)

print("\nError analysis completed!")
