
import pandas as pd
import joblib

from pathlib import Path

from sklearn.model_selection import train_test_split
from sklearn.ensemble import RandomForestClassifier
from sklearn.linear_model import LogisticRegression
from sklearn.preprocessing import StandardScaler
from sklearn.pipeline import Pipeline

from sklearn.metrics import (
    classification_report,
    confusion_matrix,
    accuracy_score,
    precision_score,
    recall_score,
    f1_score
)

# ==========================================
# 1. LOAD ACCOUNT DATASET
# ==========================================

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = (
    BASE_DIR / "dataset" /
    "processed" / "identity_account_features.csv"
)

MODEL_DIR = BASE_DIR / "models"

MODEL_DIR.mkdir(
    parents=True,
    exist_ok=True
)

df = pd.read_csv(DATA_PATH)

print("Dataset loaded:", len(df), "accounts")

# ==========================================
# 2. PREPARE FEATURES AND LABELS
# ==========================================

feature_columns = [
    "total_events",
    "is_login",
    "is_password_reset",
    "is_recovery_change",
    "is_profile_change",
    "is_new_device",
    "is_new_country",
    "failed_attempts_24h",
    "password_reset_24h",
    "recovery_change_24h",
    "profile_change_24h",
    "ip_risk_score",
    "device_trust_score",
    "geo_velocity_kmh",
    "sessions_24h",
    "mfa_success",
    "days_since_last_login",
    "is_night"
]

X = df[feature_columns]

y = df["is_suspicious_account"]

# ==========================================
# 3. SPLIT DATA
# ==========================================

X_train, X_test, y_train, y_test = train_test_split(
    X,
    y,
    test_size=0.20,
    random_state=42,
    stratify=y
)

print("\nTraining accounts:", len(X_train))
print("Testing accounts:", len(X_test))

# ==========================================
# 4. DEFINE MODELS
# ==========================================

models = {

    "Random Forest": RandomForestClassifier(
        n_estimators=200,
        class_weight="balanced",
        random_state=42,
        n_jobs=-1
    ),

    "Logistic Regression": Pipeline([
        ("scaler", StandardScaler()),
        ("classifier", LogisticRegression(
            class_weight="balanced",
            max_iter=1000,
            random_state=42
        ))
    ])

}

# ==========================================
# 5. TRAIN AND EVALUATE
# ==========================================

results = []
trained_models = {}

for name, model in models.items():

    print("\nTraining:", name)

    model.fit(X_train, y_train)

    predictions = model.predict(X_test)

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

    results.append({

        "model": name,
        "accuracy": round(accuracy, 4),
        "precision": round(precision, 4),
        "recall": round(recall, 4),
        "f1_score": round(f1, 4)

    })

    trained_models[name] = model

    print("\nClassification report:")
    print(
        classification_report(
            y_test,
            predictions,
            zero_division=0
        )
    )

    print("Confusion matrix:")
    print(confusion_matrix(y_test, predictions))

# ==========================================
# 6. MODEL COMPARISON
# ==========================================

results_df = pd.DataFrame(results)

print("\n======================================")
print(" IDENTITY MODEL COMPARISON")
print("======================================")

print(results_df.to_string(index=False))

results_df.to_csv(
    BASE_DIR / "evaluation" /
    "identity_model_comparison.csv",
    index=False
)

# ==========================================
# 7. SAVE RANDOM FOREST MODEL
# ==========================================

# Keep Random Forest as the initial
# candidate. We will decide after seeing
# the evaluation results.

bundle = {

    "model": trained_models["Random Forest"],

    "features": feature_columns,

    "model_name": "Random Forest",

    "version": "1.0.0"

}

model_path = (
    MODEL_DIR / "identity_random_forest.joblib"
)

joblib.dump(
    bundle,
    model_path
)

print("\nModel saved to:")
print(model_path)

print("\nIdentity model training completed!")
