
from pathlib import Path

import joblib
import pandas as pd

from sklearn.model_selection import train_test_split
from sklearn.metrics import (
    precision_score,
    recall_score,
    f1_score,
    accuracy_score
)

BASE_DIR = Path(__file__).resolve().parents[1]

DATA_PATH = (
    BASE_DIR / "dataset" / "processed" /
    "identity_temporal_features.csv"
)

MODEL_PATH = (
    BASE_DIR / "models" /
    "identity_temporal_model.joblib"
)

OUTPUT_PATH = (
    BASE_DIR / "evaluation" /
    "account_threshold_comparison.csv"
)

df = pd.read_csv(DATA_PATH)

bundle = joblib.load(MODEL_PATH)
model = bundle["model"]
features = bundle["features"]

X = df[features]

account_labels = df.groupby("account_id")["is_suspicious"].max()

train_accounts, test_accounts = train_test_split(
    account_labels.index,
    test_size=0.20,
    random_state=42,
    stratify=account_labels.values
)

test_df = df[df["account_id"].isin(test_accounts)].copy()

test_df["risk_score"] = model.predict_proba(
    X.loc[test_df.index]
)[:, 1]

account_results = test_df.groupby("account_id").agg(
    actual=("is_suspicious", "max"),
    highest_risk_score=("risk_score", "max")
)

thresholds = [0.30, 0.40, 0.50, 0.60, 0.70, 0.80, 0.90]

results = []

for threshold in thresholds:

    predicted = (
        account_results["highest_risk_score"] >= threshold
    ).astype(int)

    actual = account_results["actual"]

    results.append({
        "threshold": threshold,
        "accuracy": accuracy_score(actual, predicted),
        "precision": precision_score(
            actual, predicted, zero_division=0
        ),
        "recall": recall_score(
            actual, predicted, zero_division=0
        ),
        "f1": f1_score(
            actual, predicted, zero_division=0
        ),
        "flagged_accounts": int(predicted.sum())
    })

results_df = pd.DataFrame(results)

results_df.to_csv(OUTPUT_PATH, index=False)

print("\n======================================")
print(" ACCOUNT THRESHOLD COMPARISON")
print("======================================")

print(results_df.to_string(index=False))

print("\nSaved to:", OUTPUT_PATH)
print("\nThreshold analysis completed!")
