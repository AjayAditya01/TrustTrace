
import pandas as pd
import numpy as np
import joblib

from pathlib import Path

from sklearn.model_selection import train_test_split
from sklearn.ensemble import RandomForestClassifier
from sklearn.linear_model import LogisticRegression
from sklearn.preprocessing import StandardScaler
from sklearn.pipeline import Pipeline

from sklearn.metrics import (
    accuracy_score,
    precision_score,
    recall_score,
    f1_score,
    confusion_matrix,
    classification_report,
    average_precision_score
)

# ==========================================
# TRUSTTRACE IDENTITY EVENT MODEL
# ==========================================

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = (
    BASE_DIR
    / "dataset"
    / "processed"
    / "identity_event_features.csv"
)

MODEL_DIR = BASE_DIR / "models"
EVALUATION_DIR = BASE_DIR / "evaluation"

MODEL_DIR.mkdir(parents=True, exist_ok=True)
EVALUATION_DIR.mkdir(parents=True, exist_ok=True)

print("Loading identity event dataset...")

df = pd.read_csv(DATA_PATH)

# ==========================================
# FEATURES AND LABEL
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
    column for column in df.columns
    if column not in excluded_columns
]

X = df[feature_columns].copy()
y = df["is_suspicious"].astype(int)

# ==========================================
# ACCOUNT-LEVEL STRATIFIED SPLIT
# ==========================================

print("Splitting accounts into training and testing sets...")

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

train_set = set(train_accounts)
test_set = set(test_accounts)

train_mask = df["account_id"].isin(train_set)
test_mask = df["account_id"].isin(test_set)

X_train = X.loc[train_mask]
X_test = X.loc[test_mask]

y_train = y.loc[train_mask]
y_test = y.loc[test_mask]

assert train_set.isdisjoint(test_set)

print("\nTraining events:", len(X_train))
print("Testing events:", len(X_test))

print("Training suspicious events:", int(y_train.sum()))
print("Testing suspicious events:", int(y_test.sum()))

print("Account overlap:", len(train_set & test_set))

# ==========================================
# DEFINE MODELS
# ==========================================

models = {

    "Random Forest": RandomForestClassifier(
        n_estimators=300,
        max_depth=12,
        min_samples_leaf=2,
        class_weight="balanced",
        random_state=42,
        n_jobs=-1
    ),

    "Logistic Regression": Pipeline([
        ("scaler", StandardScaler()),

        ("classifier", LogisticRegression(
            class_weight="balanced",
            max_iter=2000,
            random_state=42
        ))
    ])

}

# ==========================================
# TRAIN AND EVALUATE
# ==========================================

results = []
trained_models = {}
prediction_results = {}

for name, model in models.items():

    print("\n======================================")
    print("TRAINING:", name)
    print("======================================")

    model.fit(X_train, y_train)

    predictions = model.predict(X_test)

    probabilities = model.predict_proba(X_test)[:, 1]

    accuracy = accuracy_score(
        y_test,
        predictions
    )

    precision = precision_score(
        y_test,
        predictions,
        zero_division=0
    )

    recall = recall_score(
        y_test,
        predictions,
        zero_division=0
    )

    f1 = f1_score(
        y_test,
        predictions,
        zero_division=0
    )

    average_precision = average_precision_score(
        y_test,
        probabilities
    )

    matrix = confusion_matrix(
        y_test,
        predictions,
        labels=[0, 1]
    )

    tn, fp, fn, tp = matrix.ravel()

    print("\nAccuracy:", round(accuracy, 4))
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

    results.append({

        "model": name,
        "accuracy": accuracy,
        "precision": precision,
        "recall": recall,
        "f1_score": f1,
        "average_precision": average_precision,
        "true_negatives": tn,
        "false_positives": fp,
        "false_negatives": fn,
        "true_positives": tp

    })

    trained_models[name] = model

    prediction_results[name] = {
        "predictions": predictions,
        "probabilities": probabilities
    }

# ==========================================
# SAVE MODEL COMPARISON
# ==========================================

results_df = pd.DataFrame(results)

results_path = (
    EVALUATION_DIR / "identity_event_model_comparison.csv"
)

results_df.to_csv(
    results_path,
    index=False
)

# ==========================================
# SELECT BEST CANDIDATE
# ==========================================

# F1 is used for preliminary model selection.
# This is not a calibrated fraud-risk threshold.

best_model_name = results_df.sort_values(
    ["f1_score", "average_precision"],
    ascending=False
).iloc[0]["model"]

best_model = trained_models[best_model_name]

model_bundle = {

    "model": best_model,

    "features": feature_columns,

    "model_name": best_model_name,

    "version": "2.0.0",

    "prediction_type": "event_level",

    "training_accounts": len(train_set),

    "testing_accounts": len(test_set)

}

model_path = (
    MODEL_DIR / "identity_event_model.joblib"
)

joblib.dump(
    model_bundle,
    model_path
)

# ==========================================
# SAVE HELD-OUT PREDICTIONS
# ==========================================

best_predictions = prediction_results[best_model_name]

prediction_df = df.loc[test_mask, [
    "event_id",
    "account_id",
    "timestamp",
    "event_type",
    "scenario",
    "is_suspicious"
]].copy()

prediction_df["predicted_suspicious"] = (
    best_predictions["predictions"]
)

prediction_df["suspicious_score"] = (
    best_predictions["probabilities"]
)

prediction_df.to_csv(
    EVALUATION_DIR / "identity_event_test_predictions.csv",
    index=False
)

# ==========================================
# FINAL SUMMARY
# ==========================================

print("\n======================================")
print(" TRUSTTRACE IDENTITY MODEL RESULTS")
print("======================================")

print(results_df.round(4).to_string(index=False))

print("\nSelected candidate:", best_model_name)

print("\nModel saved to:")
print(model_path)

print("\nComparison saved to:")
print(results_path)

print("\nHeld-out predictions saved to:")
print(
    EVALUATION_DIR
    / "identity_event_test_predictions.csv"
)

print("\nTraining completed!")
print("======================================")
