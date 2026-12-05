
import joblib
import pandas as pd
from pathlib import Path

# Load saved model
BASE_DIR = Path(__file__).resolve().parent
MODEL_PATH = BASE_DIR / "models" / "isolation_forest.joblib"
DATA_PATH = Path(r"D:\TrustTraceData\processed\daily_features_enhanced.csv")

bundle = joblib.load(MODEL_PATH)

model = bundle["model"]
feature_columns = bundle["features"]

# Load behavioural data
df = pd.read_csv(DATA_PATH)

# Select the exact features used during training
X = df[feature_columns].copy()

# Generate predictions
predictions = model.predict(X)
scores = model.decision_function(X)

# Prepare results
results = df[["user", "date_only"]].copy()
results["anomaly_score"] = scores
results["prediction"] = [
    "Anomaly" if value == -1 else "Normal"
    for value in predictions
]

print("\n======================================")
print("       TRUSTTRACE PREDICTION")
print("======================================")

print("Model loaded successfully!")
print("Total predictions:", len(results))
print("Anomalies:", (predictions == -1).sum())
print("Normal:", (predictions == 1).sum())

print("\nTop 10 anomalies:")

print(
    results[results["prediction"] == "Anomaly"]
    .sort_values("anomaly_score")
    .head(10)
    .to_string(index=False)
)

print("\nPrediction completed!")
print("======================================")
