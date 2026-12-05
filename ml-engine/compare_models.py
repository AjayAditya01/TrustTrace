
import pandas as pd
import time
from pathlib import Path
from sklearn.ensemble import IsolationForest
from sklearn.neighbors import LocalOutlierFactor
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
# 2. USER-LEVEL SPLIT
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

print("\nTraining observations:", len(X_train))
print("Testing observations:", len(X_test))

# ==========================================
# 3. DEFINE MODELS
# ==========================================

models = {
    "Isolation Forest": IsolationForest(
        n_estimators=200,
        contamination=0.10,
        random_state=42,
        n_jobs=-1
    ),

    "Local Outlier Factor": LocalOutlierFactor(
        n_neighbors=20,
        contamination=0.10,
        novelty=True,
        n_jobs=-1
    )
}

# ==========================================
# 4. TRAIN AND EVALUATE
# ==========================================

results = []

for name, model in models.items():

    print(f"\nTraining {name}...")

    start_time = time.time()

    model.fit(X_train)

    training_time = time.time() - start_time

    predictions = model.predict(X_test)

    anomaly_count = (predictions == -1).sum()
    normal_count = (predictions == 1).sum()

    anomaly_percentage = (
        anomaly_count / len(X_test) * 100
    )

    results.append({
        "model": name,
        "normal_observations": int(normal_count),
        "anomalies_detected": int(anomaly_count),
        "anomaly_percentage": round(
            anomaly_percentage, 2
        ),
        "training_time_seconds": round(
            training_time, 2
        )
    })

    print("Training completed!")
    print("Anomalies detected:", anomaly_count)
    print(
        "Anomaly percentage:",
        round(anomaly_percentage, 2),
        "%"
    )

# ==========================================
# 5. DISPLAY COMPARISON
# ==========================================

comparison = pd.DataFrame(results)

print("\n======================================")
print("       MODEL COMPARISON RESULTS")
print("======================================")

print(comparison.to_string(index=False))

# ==========================================
# 6. SAVE RESULTS
# ==========================================

output_path = (
    BASE_DIR / "evaluation" /
    "model_comparison.csv"
)

output_path.parent.mkdir(
    parents=True,
    exist_ok=True
)

comparison.to_csv(output_path, index=False)

print("\nResults saved to:", output_path)
print("\nModel comparison completed!")