
from pathlib import Path

import joblib
import pandas as pd

from sklearn.ensemble import RandomForestClassifier
from sklearn.model_selection import train_test_split
from sklearn.metrics import (
    precision_score,
    recall_score,
    f1_score,
    accuracy_score,
    confusion_matrix
)

BASE_DIR = Path(__file__).resolve().parents[1]

DATA_PATH = BASE_DIR / "dataset" / "processed" / "identity_temporal_features.csv"
MODEL_DIR = BASE_DIR / "models"
EVAL_DIR = BASE_DIR / "evaluation"

MODEL_DIR.mkdir(exist_ok=True)
EVAL_DIR.mkdir(exist_ok=True)

df = pd.read_csv(DATA_PATH)

features = [
    "hour",
    "is_new_device",
    "is_new_country",
    "failed_login_attempts",
    "ip_risk_score",
    "device_trust_score",
    "geo_velocity_kmh",
    "mfa_success",
    "days_since_last_login",
    "password_reset_event",
    "recovery_change_event",
    "profile_change_event",
    "failed_attempts_previous_24h",
    "failed_attempts_previous_72h",
    "recovery_changes_previous_7d",
    "password_resets_previous_7d",
    "profile_changes_previous_7d",
    "events_previous_24h",
    "events_previous_7d"
]

X = df[features]
y = df["is_suspicious"]

# One label per account for stratified account-level splitting
account_labels = df.groupby("account_id")["is_suspicious"].max()

# 60% training, 40% temporary
train_accounts, temporary_accounts = train_test_split(
    account_labels.index,
    test_size=0.40,
    random_state=123,
    stratify=account_labels.values
)

# Split temporary group equally into validation and test
temporary_labels = account_labels.loc[temporary_accounts]

validation_accounts, test_accounts = train_test_split(
    temporary_accounts,
    test_size=0.50,
    random_state=123,
    stratify=temporary_labels.values
)

def get_data(accounts):
    mask = df["account_id"].isin(accounts)
    return df.loc[mask, features], df.loc[mask, "is_suspicious"], df.loc[mask]

X_train, y_train, train_df = get_data(train_accounts)
X_val, y_val, val_df = get_data(validation_accounts)
X_test, y_test, test_df = get_data(test_accounts)

print("\nAccount split:")
print("Training:", len(train_accounts))
print("Validation:", len(validation_accounts))
print("Testing:", len(test_accounts))

print("\nTraining Random Forest...")

model = RandomForestClassifier(
    n_estimators=300,
    max_depth=12,
    min_samples_leaf=2,
    class_weight="balanced",
    random_state=42,
    n_jobs=-1
)

model.fit(X_train, y_train)

# Convert event predictions into account-level maximum scores
def account_scores(data, X_data):
    scored = data[["account_id", "is_suspicious"]].copy()

    scored["risk_score"] = model.predict_proba(X_data)[:, 1]

    return scored.groupby("account_id").agg(
        actual=("is_suspicious", "max"),
        max_event_score=("risk_score", "max")
    )

validation_results = account_scores(val_df, X_val)

# Select threshold using validation F1
thresholds = [0.30, 0.40, 0.50, 0.60, 0.70, 0.80, 0.90]

threshold_results = []

for threshold in thresholds:
    actual = validation_results["actual"]

    predicted = (
        validation_results["max_event_score"] >= threshold
    ).astype(int)

    threshold_results.append({
        "threshold": threshold,
        "precision": precision_score(actual, predicted, zero_division=0),
        "recall": recall_score(actual, predicted, zero_division=0),
        "f1": f1_score(actual, predicted, zero_division=0),
        "flagged_accounts": int(predicted.sum())
    })

threshold_df = pd.DataFrame(threshold_results)

print("\n======================================")
print(" VALIDATION THRESHOLD RESULTS")
print("======================================")

print(threshold_df.to_string(index=False))

# Select highest F1; break ties using higher recall
best = threshold_df.sort_values(
    ["f1", "recall"],
    ascending=False
).iloc[0]

selected_threshold = float(best["threshold"])

print("\nSelected threshold:", selected_threshold)

# Evaluate exactly once on the final test group
test_results = account_scores(test_df, X_test)

actual = test_results["actual"]

predicted = (
    test_results["max_event_score"] >= selected_threshold
).astype(int)

print("\n======================================")
print(" FINAL HOLDOUT TEST RESULTS")
print("======================================")

print("Threshold:", selected_threshold)
print("Accuracy:", round(accuracy_score(actual, predicted), 4))
print("Precision:", round(precision_score(actual, predicted, zero_division=0), 4))
print("Recall:", round(recall_score(actual, predicted, zero_division=0), 4))
print("F1:", round(f1_score(actual, predicted, zero_division=0), 4))

print("\nConfusion matrix:")
print(confusion_matrix(actual, predicted))

# Save candidate model and threshold
bundle = {
    "model": model,
    "features": features,
    "model_name": "Temporal Random Forest",
    "version": "3.1.0",
    "prediction_type": "event_level_temporal",
    "account_aggregation": "maximum_event_score",
    "account_threshold": selected_threshold
}

model_path = MODEL_DIR / "identity_temporal_validated_candidate.joblib"
joblib.dump(bundle, model_path)

threshold_df.to_csv(
    EVAL_DIR / "final_validation_thresholds.csv",
    index=False
)

print("\nCandidate model saved to:", model_path)
print("\nValidation completed!")
