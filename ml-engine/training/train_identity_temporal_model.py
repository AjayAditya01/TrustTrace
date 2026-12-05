
from pathlib import Path

import joblib
import pandas as pd

from sklearn.ensemble import RandomForestClassifier
from sklearn.model_selection import train_test_split
from sklearn.metrics import (
    accuracy_score,
    precision_score,
    recall_score,
    f1_score,
    average_precision_score,
    confusion_matrix,
    classification_report
)

BASE_DIR = Path(__file__).resolve().parents[1]

DATA_PATH = BASE_DIR / "dataset" / "processed" / "identity_temporal_features.csv"
MODEL_DIR = BASE_DIR / "models"
EVALUATION_DIR = BASE_DIR / "evaluation"

MODEL_DIR.mkdir(exist_ok=True)
EVALUATION_DIR.mkdir(exist_ok=True)

print("Loading temporal identity dataset...")

df = pd.read_csv(DATA_PATH)

# Features used by the model
feature_columns = [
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

X = df[feature_columns]
y = df["is_suspicious"]

# Split by account to prevent events from the same account
# appearing in both training and testing sets.
account_labels = df.groupby("account_id")["is_suspicious"].max()

train_accounts, test_accounts = train_test_split(
    account_labels.index,
    test_size=0.20,
    random_state=42,
    stratify=account_labels.values
)

train_mask = df["account_id"].isin(train_accounts)
test_mask = df["account_id"].isin(test_accounts)

X_train = X.loc[train_mask]
X_test = X.loc[test_mask]

y_train = y.loc[train_mask]
y_test = y.loc[test_mask]

print("\nDataset split:")
print("Training accounts:", len(train_accounts))
print("Testing accounts:", len(test_accounts))
print("Training events:", len(X_train))
print("Testing events:", len(X_test))
print("Account overlap:", len(set(train_accounts) & set(test_accounts)))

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

print("\nEvaluating model...")

predictions = model.predict(X_test)
probabilities = model.predict_proba(X_test)[:, 1]

accuracy = accuracy_score(y_test, predictions)
precision = precision_score(y_test, predictions, zero_division=0)
recall = recall_score(y_test, predictions, zero_division=0)
f1 = f1_score(y_test, predictions, zero_division=0)
average_precision = average_precision_score(y_test, probabilities)

print("\n======================================")
print(" TEMPORAL IDENTITY MODEL RESULTS")
print("======================================")

print(f"Accuracy:          {accuracy:.4f}")
print(f"Precision:         {precision:.4f}")
print(f"Recall:            {recall:.4f}")
print(f"F1 Score:          {f1:.4f}")
print(f"Average Precision: {average_precision:.4f}")

print("\nConfusion Matrix:")
print(confusion_matrix(y_test, predictions))

print("\nClassification Report:")
print(classification_report(y_test, predictions, zero_division=0))

# Save model and feature configuration
model_bundle = {
    "model": model,
    "features": feature_columns,
    "model_name": "Random Forest with Temporal Features",
    "version": "3.0.0",
    "prediction_type": "event_level_temporal",
    "training_accounts": len(train_accounts),
    "testing_accounts": len(test_accounts)
}

model_path = MODEL_DIR / "identity_temporal_model.joblib"
joblib.dump(model_bundle, model_path)

# Save predictions for later error analysis
results = df.loc[test_mask, [
    "event_id",
    "account_id",
    "event_type",
    "scenario",
    "is_suspicious"
]].copy()

results["predicted"] = predictions
results["risk_score"] = probabilities

results.to_csv(
    EVALUATION_DIR / "identity_temporal_test_predictions.csv",
    index=False
)

print("\nModel saved to:", model_path)
print("Predictions saved to:", EVALUATION_DIR / "identity_temporal_test_predictions.csv")
print("\nTemporal model training completed!")
