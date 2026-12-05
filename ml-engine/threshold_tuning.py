
import pandas as pd
from pathlib import Path
from sklearn.ensemble import IsolationForest
from sklearn.model_selection import GroupShuffleSplit

# ==========================================
# 1. LOAD DATA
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

X = df[feature_columns]
groups = df["user"]

# ==========================================
# 2. SPLIT BY USER
# ==========================================

splitter = GroupShuffleSplit(
    n_splits=1,
    test_size=0.20,
    random_state=42
)

train_idx, test_idx = next(
    splitter.split(X, groups=groups)
)

X_train = X.iloc[train_idx]
X_test = X.iloc[test_idx]

# ==========================================
# 3. TRAIN ISOLATION FOREST
# ==========================================

model = IsolationForest(
    n_estimators=200,
    contamination="auto",
    random_state=42,
    n_jobs=-1
)

model.fit(X_train)

# ==========================================
# 4. GET ANOMALY SCORES
# ==========================================

scores = model.decision_function(X_test)

# ==========================================
# 5. TEST DIFFERENT THRESHOLDS
# ==========================================

thresholds = [
    0.00,
    0.02,
    0.05,
    0.08
]

results = []

for threshold in thresholds:

    predictions = scores < threshold

    anomaly_count = predictions.sum()
    normal_count = len(predictions) - anomaly_count

    percentage = (
        anomaly_count / len(predictions) * 100
    )

    results.append({
        "threshold": threshold,
        "normal_observations": int(normal_count),
        "anomalies_detected": int(anomaly_count),
        "anomaly_percentage": round(percentage, 2)
    })

# ==========================================
# 6. DISPLAY RESULTS
# ==========================================

results_df = pd.DataFrame(results)

print("\n======================================")
print("       THRESHOLD TUNING RESULTS")
print("======================================")

print(results_df.to_string(index=False))

# ==========================================
# 7. SAVE RESULTS
# ==========================================

output_path = (
    BASE_DIR / "evaluation" /
    "threshold_comparison.csv"
)

output_path.parent.mkdir(
    parents=True,
    exist_ok=True
)

results_df.to_csv(output_path, index=False)

print("\nResults saved to:", output_path)
print("\nThreshold tuning completed!")
