# TRUSTTRACE ML MODEL
import pandas as pd
from sklearn.ensemble import IsolationForest
import joblib
from pathlib import Path
# Load the enhanced dataset
DATA_PATH = r"D:\TrustTraceData\processed\daily_features_enhanced.csv"

df = pd.read_csv(DATA_PATH)

# Select behavioural features
feature_columns = [
    "total_file_events",
    "unique_computers",
    "after_hours_ratio",
    "is_weekend",
    "executable_ratio",
    "jpeg_image_ratio",
    "office_document_ratio",
    "pdf_ratio",
    "unknown_format_ratio",
    "zip_archive_ratio"
]

# Create the ML input dataset
X = df[feature_columns].copy()

# STEP 3C: DUPLICATE FEATURE INVESTIGATION

total_rows = len(X)

unique_feature_rows = len(X.drop_duplicates())

duplicate_rows = total_rows - unique_feature_rows

print("\n--- DUPLICATE FEATURE INVESTIGATION ---")

print("Total user-day observations:", total_rows)

print("Unique feature combinations:", unique_feature_rows)

print("Repeated observations:", duplicate_rows)

print(
    "Percentage of repeated observations:",
    round(duplicate_rows / total_rows * 100, 2),
    "%"
)

print("\n======================================")
print("     TRUSTTRACE ML FEATURE PREPARATION")
print("======================================")

print("\nDataset shape:", X.shape)
print("Number of features:", len(feature_columns))
print("Number of records:", len(X))

print("\nSelected features:")
for feature in feature_columns:
    print("-", feature)

print("\nMissing values:", X.isnull().sum().sum())
print("Duplicate rows:", X.duplicated().sum())

print("\nFeature preparation completed!")
print("======================================")

model = IsolationForest(
    n_estimators=200,
    contamination="auto",
    random_state=42,
    n_jobs=-1
)

print("\nIsolation Forest initialized successfully!")
print("Number of trees:", model.n_estimators)
print("Contamination:", model.contamination)
print("Random state:", model.random_state)


print("\n======================================")
print("       TRAINING TRUSTTRACE MODEL")
print("======================================")

# Train the model using behavioural features
model.fit(X)

print("\nModel training completed successfully!")

print("Training observations:", len(X))
print("Features learned:", len(feature_columns))
print("Isolation trees:", model.n_estimators)

print("\nTrustTrace anomaly detector is now trained!")
print("======================================")

# STEP 3F: DETECT ANOMALIES

print("\n======================================")
print("       TRUSTTRACE ANOMALY DETECTION")
print("======================================")

# Predict normal and anomalous observations
predictions = model.predict(X)

# Calculate anomaly scores
anomaly_scores = model.decision_function(X)

# Add results to the original dataset
results = df.copy()

results["anomaly_score"] = anomaly_scores

results["anomaly_status"] = predictions

# Convert predictions into readable labels
results["anomaly_status"] = results[
    "anomaly_status"
].map({
    1: "Normal",
    -1: "Anomaly"
})

# Count detected anomalies
anomaly_count = (predictions == -1).sum()

normal_count = (predictions == 1).sum()

print("\nTotal observations:", len(results))

print("Normal observations:", normal_count)

print("Anomalies detected:", anomaly_count)

print(
    "Anomaly percentage:",
    round(anomaly_count / len(results) * 100, 2),
    "%"
)

print("\nAnomaly detection completed!")
print("======================================")
# STEP 3G: INSPECT TOP ANOMALIES

print("\n======================================")
print("       TOP DETECTED ANOMALIES")
print("======================================")

# Filter only anomalous observations
anomalies = results[
    results["anomaly_status"] == "Anomaly"
].copy()

# Sort by anomaly score
# Lower scores indicate more unusual observations
anomalies = anomalies.sort_values(
    by="anomaly_score",
    ascending=True
)

# Display the 10 most unusual observations
print(
    anomalies[
        [
            "user",
            "date_only",
            "total_file_events",
            "unique_computers",
            "after_hours_ratio",
            "anomaly_score"
        ]
    ].head(10).to_string(index=False)
)

print("\nInspection completed!")
print("======================================")
# STEP 3H: SAVE TRAINED MODEL

print("\n======================================")
print("       SAVING TRUSTTRACE MODEL")
print("======================================")

# Create the models directory if it doesn't exist
model_dir = Path(__file__).resolve().parent / "models"
model_dir.mkdir(parents=True, exist_ok=True)

# Define model file path
model_path = model_dir / "isolation_forest.joblib"

# Save model and feature information together
model_bundle = {
    "model": model,
    "features": feature_columns
}

joblib.dump(model_bundle, model_path)

print("\nModel saved successfully!")
print("Location:", model_path)
print("Features saved:", len(feature_columns))

print("\nTrustTrace model is now reusable!")
print("======================================")

# STEP 5A: ANOMALY SCORE ANALYSIS

print("\n======================================")
print("       ANOMALY SCORE ANALYSIS")
print("======================================")

# Overall score statistics
print("\nOverall anomaly score statistics:")

print(
    results["anomaly_score"].describe().round(6)
)

# Separate normal and anomalous scores
normal_scores = results.loc[
    results["anomaly_status"] == "Normal",
    "anomaly_score"
]

anomaly_scores = results.loc[
    results["anomaly_status"] == "Anomaly",
    "anomaly_score"
]

print("\nNORMAL OBSERVATIONS")
print("Minimum:", round(normal_scores.min(), 6))
print("Maximum:", round(normal_scores.max(), 6))
print("Average:", round(normal_scores.mean(), 6))

print("\nANOMALOUS OBSERVATIONS")
print("Minimum:", round(anomaly_scores.min(), 6))
print("Maximum:", round(anomaly_scores.max(), 6))
print("Average:", round(anomaly_scores.mean(), 6))

print("\nScore analysis completed!")
print("======================================")
