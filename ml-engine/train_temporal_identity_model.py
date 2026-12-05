
import pandas as pd
import joblib

from pathlib import Path
from sklearn.model_selection import train_test_split
from sklearn.ensemble import RandomForestClassifier

from sklearn.metrics import (
    accuracy_score,
    precision_score,
    recall_score,
    f1_score,
    average_precision_score,
    confusion_matrix,
    classification_report
)

# ==========================================
# TRUSTTRACE TEMPORAL IDENTITY MODEL
# ==========================================

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = (
    BASE_DIR
    / "dataset"
    / "processed"
    / "identity_temporal_features.csv"
)

MODEL_DIR = BASE_DIR / "models"
EVALUATION_DIR = BASE_DIR / "evaluation"

MODEL_DIR.mkdir(exist_ok=True)
EVALUATION_DIR.mkdir(exist_ok=True)

print("Loading temporal identity dataset...")

df = pd.read_csv(DATA_PATH)

# ==========================================
# SELECT FEATURES
# ==========================================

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
    col for col in df.columns
    if col not in excluded_columns
]

X = df[feature_columns].copy()
y = df["is_suspicious"].astype(int)

# ==========================================
# ACCOUNT-LEVEL SPLIT
# ==========================================

print("Creating account-level split...")

account_labels = (
    df.groupby("account_id")["is_suspicious"]
    .max()
)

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

assert set(train_accounts).isdisjoint(set(test_accounts))

print("\nTraining events:", len(X_train))
print("Testing events:", len(X_test))
print("Training attacks:", int(y_train.sum()))
print("Testing attacks:", int(y_test.sum()))

# ==========================================
# TRAIN MODEL
# ==========================================

print("\nTraining temporal Random Forest...")

model = RandomForestClassifier(
    n_estimators=300,
    max_depth=12,
    min_samples_leaf=2,
    class_weight="balanced",
    random_state=42,
    n_jobs=-1
)

model.fit(X_train, y_train)

# ==========================================
# EVALUATION
# ==========================================

predictions = model.predict(X_test)

probabilities = model.predict_proba(X_test)[:, 1]

accuracy = accuracy_score(y_test, predictions)
precision = precision_score(y_test, predictions, zero_division=0)
recall = recall_score(y_test, predictions, zero_division=0)
f1 = f1_score(y_test, predictions, zero_division=0)

average_precision = average_precision_score(
    y_test,
    probabilities
)

matrix = confusion_matrix(
    y_test,
    predictions,
    labels=[0, 1]
)

print("\n======================================")
print(" TEMPORAL MODEL RESULTS")
print("======================================")

print("Accuracy:", round(accuracy, 4))
print("Precision:", round(precision, 4))
print("Recall:", round(recall, 4))
print("F1-score:", round(f1, 4))
print("Average precision:", round(average_precision, 4))

print("\nConfusion matrix:")
print(matrix)

print("\nClassification report:")

print(
    classification_report(
        y_test,
        predictions,
        zero_division=0
    )
)

# ==========================================
# SAVE MODEL
# ==========================================

bundle = {
    "model": model,
    "features": feature_columns,
    "model_name": "Temporal Random Forest",
    "version": "3.0.0",
    "prediction_type": "event_level_temporal",
    "training_accounts": len(train_accounts),
    "testing_accounts": len(test_accounts)
}

model_path = MODEL_DIR / "identity_temporal_model.joblib"

joblib.dump(bundle, model_path)

# ==========================================
# SAVE PREDICTIONS
# ==========================================

prediction_df = df.loc[
    test_mask,
    [
        "event_id",
        "account_id",
        "timestamp",
        "event_type",
        "scenario",
        "is_suspicious"
    ]
].copy()

prediction_df["predicted_suspicious"] = predictions

prediction_df["suspicious_score"] = probabilities

prediction_path = (
    EVALUATION_DIR
    / "identity_temporal_test_predictions.csv"
)

prediction_df.to_csv(
    prediction_path,
    index=False
)

# ==========================================
# SAVE METRICS
# ==========================================

metrics_df = pd.DataFrame([{
    "model": "Temporal Random Forest",
    "accuracy": accuracy,
    "precision": precision,
    "recall": recall,
    "f1_score": f1,
    "average_precision": average_precision
}])

metrics_path = (
    EVALUATION_DIR
    / "identity_temporal_model_metrics.csv"
)

metrics_df.to_csv(metrics_path, index=False)

# ==========================================
# FINAL SUMMARY
# ==========================================

print("\nModel saved to:")
print(model_path)

print("\nPredictions saved to:")
print(prediction_path)

print("\nMetrics saved to:")
print(metrics_path)

print("\nTemporal model training completed!")
