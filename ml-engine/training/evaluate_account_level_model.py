
from pathlib import Path

import joblib
import pandas as pd

from sklearn.model_selection import train_test_split
from sklearn.metrics import (
    accuracy_score,
    precision_score,
    recall_score,
    f1_score,
    confusion_matrix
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

df = pd.read_csv(DATA_PATH)

bundle = joblib.load(MODEL_PATH)

model = bundle["model"]
features = bundle["features"]

X = df[features]
y = df["is_suspicious"]

# Recreate the same account-level split
account_labels = df.groupby("account_id")["is_suspicious"].max()

train_accounts, test_accounts = train_test_split(
    account_labels.index,
    test_size=0.20,
    random_state=42,
    stratify=account_labels.values
)

test_mask = df["account_id"].isin(test_accounts)

test_df = df.loc[test_mask].copy()

# Predict event-level probabilities
test_df["risk_score"] = model.predict_proba(
    X.loc[test_mask]
)[:, 1]

# Account-level prediction:
# Flag an account if any event reaches the threshold.
threshold = 0.5

account_results = test_df.groupby("account_id").agg(
    actual=("is_suspicious", "max"),
    highest_risk_score=("risk_score", "max")
)

account_results["predicted"] = (
    account_results["highest_risk_score"] >= threshold
).astype(int)

actual = account_results["actual"]
predicted = account_results["predicted"]

print("\n======================================")
print(" ACCOUNT-LEVEL MODEL EVALUATION")
print("======================================")

print("Accounts evaluated:", len(account_results))
print("Threshold:", threshold)

print(f"Accuracy:  {accuracy_score(actual, predicted):.4f}")
print(f"Precision: {precision_score(actual, predicted, zero_division=0):.4f}")
print(f"Recall:    {recall_score(actual, predicted, zero_division=0):.4f}")
print(f"F1 Score:  {f1_score(actual, predicted, zero_division=0):.4f}")

print("\nConfusion Matrix:")
print(confusion_matrix(actual, predicted))

print("\nAccount-level evaluation completed!")
