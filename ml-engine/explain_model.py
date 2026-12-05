
import pandas as pd
import numpy as np
import joblib
from pathlib import Path

# ==========================================
# 1. LOAD DATA AND MODEL
# ==========================================

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = Path(
    r"D:\TrustTraceData\processed\daily_features_enhanced.csv"
)

MODEL_PATH = BASE_DIR / "models" / "isolation_forest.joblib"

df = pd.read_csv(DATA_PATH)

bundle = joblib.load(MODEL_PATH)

model = bundle["model"]
feature_columns = bundle["features"]

X = df[feature_columns].copy()

print("\nModel and dataset loaded successfully!")
print("Total observations:", len(X))

# ==========================================
# 2. GLOBAL FEATURE IMPORTANCE
# ==========================================

print("\nCalculating feature importance...")

baseline_scores = model.decision_function(X)

rng = np.random.default_rng(42)

importance_results = []

for feature in feature_columns:

    score_changes = []

    for _ in range(5):

        shuffled_X = X.copy()

        shuffled_X[feature] = rng.permutation(
            shuffled_X[feature].values
        )

        shuffled_scores = model.decision_function(
            shuffled_X
        )

        impact = np.mean(
            np.abs(shuffled_scores - baseline_scores)
        )

        score_changes.append(impact)

    importance_results.append({
        "feature": feature,
        "importance": np.mean(score_changes)
    })

importance_df = pd.DataFrame(importance_results)

importance_df = importance_df.sort_values(
    "importance",
    ascending=False
)

print("\n======================================")
print("       GLOBAL FEATURE IMPORTANCE")
print("======================================")

print(importance_df.to_string(index=False))

# ==========================================
# 3. IDENTIFY ANOMALOUS USER-DAYS
# ==========================================

predictions = model.predict(X)

scores = model.decision_function(X)

df["anomaly_score"] = scores

df["anomaly_status"] = np.where(
    predictions == -1,
    "Anomaly",
    "Normal"
)

anomalies = df[
    df["anomaly_status"] == "Anomaly"
].copy()

# ==========================================
# 4. LOCAL FEATURE EXPLANATIONS
# ==========================================

print("\nGenerating local explanations...")

feature_medians = X.median()

feature_iqrs = (
    X.quantile(0.75) - X.quantile(0.25)
).replace(0, np.nan)

local_results = []

for _, record in anomalies.iterrows():

    explanations = []

    for feature in feature_columns:

        value = record[feature]
        median = feature_medians[feature]
        iqr = feature_iqrs[feature]

        if pd.isna(iqr):
            continue

        deviation = abs(value - median) / iqr

        if deviation >= 1.5:

            explanations.append({
                "feature": feature,
                "value": round(float(value), 4),
                "typical_median": round(float(median), 4),
                "iqr_deviation": round(float(deviation), 2)
            })

    explanations.sort(
        key=lambda x: x["iqr_deviation"],
        reverse=True
    )

    for explanation in explanations[:3]:

        local_results.append({
            "user": record["user"],
            "date": record["date_only"],
            "anomaly_score": record["anomaly_score"],
            "feature": explanation["feature"],
            "observed_value": explanation["value"],
            "dataset_median": explanation["typical_median"],
            "iqr_deviation": explanation["iqr_deviation"]
        })

# ==========================================
# 5. SAVE RESULTS
# ==========================================

output_folder = BASE_DIR / "evaluation"

output_folder.mkdir(
    parents=True,
    exist_ok=True
)

importance_path = (
    output_folder / "feature_importance.csv"
)

local_path = (
    output_folder / "local_anomaly_explanations.csv"
)

importance_df.to_csv(
    importance_path,
    index=False
)

local_df = pd.DataFrame(local_results)

local_df.to_csv(
    local_path,
    index=False
)

# ==========================================
# 6. DISPLAY SUMMARY
# ==========================================

print("\n======================================")
print("       EXPLAINABILITY SUMMARY")
print("======================================")

print("Total anomalies:", len(anomalies))

print(
    "Anomalies with feature explanations:",
    local_df["user"].nunique()
    if not local_df.empty else 0
)

print("\nTop global features:")

print(
    importance_df.head(5).to_string(index=False)
)

print("\nFiles saved:")
print(importance_path)
print(local_path)

print("\nExplainability analysis completed!")
