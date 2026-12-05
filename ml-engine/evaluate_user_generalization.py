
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

X = df[feature_columns].copy()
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

train_users = set(groups.iloc[train_idx])
test_users = set(groups.iloc[test_idx])

print("\n======================================")
print("    USER-LEVEL TRAIN-TEST SPLIT")
print("======================================")

print("Total users:", groups.nunique())
print("Training users:", len(train_users))
print("Testing users:", len(test_users))

print("Training observations:", len(X_train))
print("Testing observations:", len(X_test))

print(
    "Overlapping users:",
    len(train_users.intersection(test_users))
)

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
# 4. EVALUATE UNSEEN USERS
# ==========================================

predictions = model.predict(X_test)
scores = model.decision_function(X_test)

anomaly_count = (predictions == -1).sum()
normal_count = (predictions == 1).sum()

print("\n======================================")
print("    UNSEEN USER EVALUATION")
print("======================================")

print("Test observations:", len(X_test))
print("Normal observations:", normal_count)
print("Anomalies detected:", anomaly_count)

print(
    "Anomaly percentage:",
    round(anomaly_count / len(X_test) * 100, 2),
    "%"
)

print("\nAnomaly score statistics:")
print(pd.Series(scores).describe())

# ==========================================
# 5. SAVE RESULTS
# ==========================================

results = df.iloc[test_idx][
    ["user", "date_only"]
].copy()

results["anomaly_score"] = scores
results["anomaly_status"] = [
    "Anomaly" if value == -1 else "Normal"
    for value in predictions
]

output_path = (
    BASE_DIR / "evaluation" /
    "unseen_user_predictions.csv"
)

output_path.parent.mkdir(
    parents=True,
    exist_ok=True
)

results.to_csv(output_path, index=False)

print("\nResults saved to:", output_path)
print("\nUser-level evaluation completed!")
print("======================================")
