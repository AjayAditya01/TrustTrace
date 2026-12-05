
import pandas as pd
import joblib
from pathlib import Path

# ==========================================
# 1. LOAD DATA AND TRAINED MODEL
# ==========================================

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = Path(
    r"D:\TrustTraceData\processed\daily_features_enhanced.csv"
)

LABEL_PATH = Path(
    r"D:\TrustTraceData\raw\answers\insiders.csv"
)

MODEL_PATH = BASE_DIR / "models" / "isolation_forest.joblib"

df = pd.read_csv(DATA_PATH)
labels = pd.read_csv(LABEL_PATH)

# ==========================================
# FILTER CERT DATASET VERSION 4.2
# ==========================================

print("\nOriginal dataset versions:")
print(labels["dataset"].value_counts())

# Keep only CERT r4.2 incident labels
labels = labels[labels["dataset"] == 4.2].copy()

print("\nCERT r4.2 incident labels:", len(labels))

print("\nInvalid start-date records:")
print(labels[labels["start"].astype(str).str.startswith("/")])
bundle = joblib.load(MODEL_PATH)

model = bundle["model"]
feature_columns = bundle["features"]

# ==========================================
# 2. GENERATE MODEL PREDICTIONS
# ==========================================

X = df[feature_columns].copy()

predictions = model.predict(X)
scores = model.decision_function(X)

df["anomaly_score"] = scores
df["anomaly_status"] = [
    "Anomaly" if value == -1 else "Normal"
    for value in predictions
]

df["date_only"] = pd.to_datetime(
    df["date_only"],
    errors="coerce"
)

# ==========================================
# 3. PREPARE INCIDENT LABELS
# ==========================================

# DEBUG: Inspect dataset versions

print("\nDataset version values:")
print(labels["dataset"].value_counts().to_string())

print("\nDataset column data type:")
print(labels["dataset"].dtype)

labels["start"] = pd.to_datetime(
    labels["start"],
    errors="coerce"
)

labels["end"] = pd.to_datetime(
    labels["end"],
    errors="coerce"
)

labels = labels.dropna(
    subset=["user", "start", "end"]
)

# ==========================================
# 4. COMPARE INCIDENT WINDOWS
# ==========================================

incident_results = []

for _, incident in labels.iterrows():

    user = incident["user"]
    start_date = incident["start"].normalize()
    end_date = incident["end"].normalize()

    user_records = df[
        (df["user"] == user) &
        (df["date_only"] >= start_date) &
        (df["date_only"] <= end_date)
    ]

    if user_records.empty:
        continue

    anomaly_count = (
        user_records["anomaly_status"] == "Anomaly"
    ).sum()

    incident_results.append({
        "user": user,
        "start": start_date,
        "end": end_date,
        "observed_user_days": len(user_records),
        "anomalous_user_days": int(anomaly_count),
        "normal_user_days": int(
            len(user_records) - anomaly_count
        ),
        "anomaly_percentage": round(
            anomaly_count / len(user_records) * 100, 2
        )
    })

# ==========================================
# 5. DISPLAY RESULTS
# ==========================================

results = pd.DataFrame(incident_results)

print("\n======================================")
print("    CERT INCIDENT COMPARISON")
print("======================================")

print("\nTotal r4.2 incident labels:", len(labels))
print("Incidents with observed user-days:", len(results))

if not results.empty:

    print(
        "\nIncidents with at least one anomalous day:",
        (results["anomalous_user_days"] > 0).sum()
    )

    print(
        "Incidents with no anomalous days:",
        (results["anomalous_user_days"] == 0).sum()
    )

    print(
        "\nAverage anomalous user-day percentage:",
        round(results["anomaly_percentage"].mean(), 2),
        "%"
    )

    print("\nTop 10 incident comparisons:")

    print(
        results.sort_values(
            "anomaly_percentage",
            ascending=False
        ).head(10).to_string(index=False)
    )

    output_path = (
        BASE_DIR / "evaluation" /
        "cert_incident_comparison.csv"
    )

    output_path.parent.mkdir(
        parents=True,
        exist_ok=True
    )

    results.to_csv(output_path, index=False)
    

# STEP 5C: INCIDENT-WINDOW ANOMALY ANALYSIS

print("\n======================================")
print(" INCIDENT-WINDOW ANOMALY ANALYSIS")
print("======================================")

incident_anomalies = []

for _, incident in labels.iterrows():

    user = incident["user"]

    start_date = incident["start"].normalize()
    end_date = incident["end"].normalize()

    user_records = df[
        (df["user"] == user) &
        (df["date_only"] >= start_date) &
        (df["date_only"] <= end_date)
    ].copy()

    # Keep only anomalous records
    flagged = user_records[
        user_records["anomaly_status"] == "Anomaly"
    ]

    for _, record in flagged.iterrows():

        incident_anomalies.append({
            "user": user,
            "date": record["date_only"],
            "total_file_events": record["total_file_events"],
            "unique_computers": record["unique_computers"],
            "after_hours_ratio": record["after_hours_ratio"],
            "anomaly_score": record["anomaly_score"]
        })

incident_anomalies_df = pd.DataFrame(incident_anomalies)

print("\nAnomalous user-days INSIDE incident windows:",
      len(incident_anomalies_df))

if not incident_anomalies_df.empty:

    print("\nTop 15 incident-window anomalies:")

    print(
        incident_anomalies_df.sort_values(
            "anomaly_score"
        ).head(15).to_string(index=False)
    )

    output_path = (
        BASE_DIR / "evaluation" /
        "incident_window_anomalies.csv"
    )

    incident_anomalies_df.to_csv(
        output_path,
        index=False
    )

    print("\nSaved to:", output_path)

print("\nAnalysis completed!")
print("======================================")

# STEP 5D: CONTAMINATION EXPERIMENT

from sklearn.ensemble import IsolationForest

print("\n======================================")
print("    CONTAMINATION EXPERIMENT")
print("======================================")

contamination_values = [0.05, 0.10, 0.15, 0.20]

experiment_results = []

X = df[feature_columns].copy()

for contamination in contamination_values:

    experiment_model = IsolationForest(
        n_estimators=200,
        contamination=contamination,
        random_state=42,
        n_jobs=-1
    )

    experiment_model.fit(X)

    predictions = experiment_model.predict(X)

    anomaly_count = (predictions == -1).sum()

    experiment_results.append({
        "contamination": contamination,
        "anomalies_detected": int(anomaly_count),
        "anomaly_percentage": round(
            anomaly_count / len(X) * 100, 2
        )
    })

experiment_df = pd.DataFrame(experiment_results)

print("\nExperiment results:")
print(experiment_df.to_string(index=False))

print("\nExperiment completed!")
print("======================================")

# STEP 5D.2: TREE COUNT EXPERIMENT

print("\n======================================")
print("       TREE COUNT EXPERIMENT")
print("======================================")

tree_values = [50, 100, 200, 300, 500]

tree_results = []

for trees in tree_values:

    experiment_model = IsolationForest(
        n_estimators=trees,
        contamination="auto",
        random_state=42,
        n_jobs=-1
    )

    experiment_model.fit(X)

    predictions = experiment_model.predict(X)

    anomaly_count = (predictions == -1).sum()

    tree_results.append({
        "number_of_trees": trees,
        "anomalies_detected": int(anomaly_count),
        "anomaly_percentage": round(
            anomaly_count / len(X) * 100, 2
        )
    })

tree_df = pd.DataFrame(tree_results)

print("\nTree experiment results:")
print(tree_df.to_string(index=False))

print("\nTree experiment completed!")
print("======================================")

# STEP 5E: COMPARE TREE CONFIGURATIONS
# USING INCIDENT-WINDOW OVERLAP

print("\n======================================")
print("   TREE CONFIGURATION COMPARISON")
print("======================================")

comparison_results = []

for trees in [50, 100, 200, 300, 500]:

    test_model = IsolationForest(
        n_estimators=trees,
        contamination="auto",
        random_state=42,
        n_jobs=-1
    )

    test_model.fit(X)

    test_predictions = test_model.predict(X)

    test_df = df[["user", "date_only"]].copy()

    test_df["prediction"] = test_predictions

    total_observed = 0
    total_anomalies = 0
    incidents_detected = 0

    for _, incident in labels.iterrows():

        user = incident["user"]

        start = incident["start"].normalize()
        end = incident["end"].normalize()

        records = test_df[
            (test_df["user"] == user) &
            (test_df["date_only"] >= start) &
            (test_df["date_only"] <= end)
        ]

        if records.empty:
            continue

        anomaly_count = (
            records["prediction"] == -1
        ).sum()

        total_observed += len(records)
        total_anomalies += anomaly_count

        if anomaly_count > 0:
            incidents_detected += 1

    comparison_results.append({
        "trees": trees,
        "observed_user_days": total_observed,
        "anomalous_user_days": int(total_anomalies),
        "incidents_with_anomalies": incidents_detected,
        "anomaly_percentage": round(
            total_anomalies / total_observed * 100, 2
        ) if total_observed else 0
    })

comparison_df = pd.DataFrame(comparison_results)

print("\nConfiguration comparison:")
print(comparison_df.to_string(index=False))

print("\nComparison completed!")
print("======================================")

# STEP 5F: SAVE TREE COMPARISON RESULTS

comparison_path = (
    BASE_DIR / "evaluation" /
    "tree_configuration_comparison.csv"
)

comparison_df.to_csv(
    comparison_path,
    index=False
)

print("\nTree comparison saved successfully!")
print("Location:", comparison_path)
