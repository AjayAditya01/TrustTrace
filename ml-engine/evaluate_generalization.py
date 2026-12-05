import pandas as pd

from pathlib import Path
from sklearn.ensemble import IsolationForest
from sklearn.metrics import classification_report

# ==========================================
# 1. LOAD DATASET
# ==========================================

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = Path(
    r"D:\TrustTraceData\processed\daily_features_enhanced.csv"
)

df = pd.read_csv(DATA_PATH)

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

X = df[feature_columns].copy()

# ==========================================
# 2. CHRONOLOGICAL TRAIN-TEST SPLIT
# ==========================================

# ==========================================
# CHRONOLOGICAL DATE-BASED SPLIT
# ==========================================

dates = pd.to_datetime(df["date_only"])

unique_dates = sorted(dates.unique())

split_index = int(len(unique_dates) * 0.80)

split_date = unique_dates[split_index]

train_mask = dates < split_date
test_mask = dates >= split_date

X_train = X.loc[train_mask].copy()
X_test = X.loc[test_mask].copy()

print("\nTraining ends before:", split_date)
print("Testing starts from:", split_date)

print("\n======================================")
print("    TRAIN-TEST DATA SPLIT")
print("======================================")

print("Total observations:", len(X))
print("Training observations:", len(X_train))
print("Testing observations:", len(X_test))

# ==========================================
# 3. TRAIN MODEL
# ==========================================

model = IsolationForest(
    n_estimators=200,
    contamination="auto",
    random_state=42,
    n_jobs=-1
)

model.fit(X_train)

print("\nModel training completed!")

# ==========================================
# 4. PREDICT ON UNSEEN DATA
# ==========================================

predictions = model.predict(X_test)

scores = model.decision_function(X_test)

anomaly_count = (predictions == -1).sum()
normal_count = (predictions == 1).sum()

print("\n======================================")
print("    UNSEEN DATA EVALUATION")
print("======================================")

print("Total test observations:", len(X_test))
print("Normal observations:", normal_count)
print("Anomalies detected:", anomaly_count)

print(
    "Anomaly percentage:",
    round(anomaly_count / len(X_test) * 100, 2),
    "%"
)

print("\nAnomaly score statistics:")
print(
    pd.Series(scores).describe().round(6)
)


# ==========================================
# 5. SAVE TEST RESULTS
# ==========================================

results = df.loc[
    test_mask,
    ["user", "date_only"]
].copy()

results["anomaly_score"] = scores

results["anomaly_status"] = [
    "Anomaly" if value == -1 else "Normal"
    for value in predictions
]

output_path = (
    BASE_DIR / "evaluation" /
    "unseen_test_predictions.csv"
)

output_path.parent.mkdir(
    parents=True,
    exist_ok=True
)

results.to_csv(output_path, index=False)

print("\nResults saved to:", output_path)

print("\nEvaluation completed!")
print("======================================")
