
from pathlib import Path

import joblib
import pandas as pd

from sklearn.model_selection import train_test_split
from sklearn.inspection import permutation_importance

BASE_DIR = Path(__file__).resolve().parents[1]

DATA_PATH = BASE_DIR / "dataset" / "processed" / "identity_temporal_features.csv"
MODEL_PATH = BASE_DIR / "models" / "identity_temporal_model.joblib"
OUTPUT_PATH = BASE_DIR / "evaluation" / "temporal_feature_importance.csv"

print("Loading dataset and trained model...")

df = pd.read_csv(DATA_PATH)
bundle = joblib.load(MODEL_PATH)

model = bundle["model"]
feature_columns = bundle["features"]

X = df[feature_columns]
y = df["is_suspicious"]

# Recreate the exact account-level test split
account_labels = df.groupby("account_id")["is_suspicious"].max()

train_accounts, test_accounts = train_test_split(
    account_labels.index,
    test_size=0.20,
    random_state=42,
    stratify=account_labels.values
)

test_mask = df["account_id"].isin(test_accounts)

X_test = X.loc[test_mask]
y_test = y.loc[test_mask]

print("Calculating permutation importance...")
print("This may take a little time.")

result = permutation_importance(
    model,
    X_test,
    y_test,
    scoring="average_precision",
    n_repeats=5,
    random_state=42,
    n_jobs=-1
)

importance_df = pd.DataFrame({
    "feature": feature_columns,
    "importance_mean": result.importances_mean,
    "importance_std": result.importances_std
})

importance_df = importance_df.sort_values(
    by="importance_mean",
    ascending=False
)

importance_df.to_csv(OUTPUT_PATH, index=False)

print("\n======================================")
print(" TEMPORAL FEATURE IMPORTANCE")
print("======================================")

print(importance_df.to_string(index=False))

print("\nSaved to:", OUTPUT_PATH)
print("\nAnalysis completed!")
