
import pandas as pd
import joblib

from pathlib import Path
from sklearn.inspection import permutation_importance

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = (
    BASE_DIR
    / "dataset"
    / "processed"
    / "identity_event_features.csv"
)

MODEL_PATH = (
    BASE_DIR
    / "models"
    / "identity_event_model.joblib"
)

print("Loading model and test data...")

df = pd.read_csv(DATA_PATH)

bundle = joblib.load(MODEL_PATH)

model = bundle["model"]
feature_columns = bundle["features"]

# Recreate the exact account-level test split.

from sklearn.model_selection import train_test_split

account_labels = (
    df.groupby("account_id")["is_suspicious"]
    .max()
)

train_accounts, test_accounts = train_test_split(
    account_labels.index,
    test_size=0.20,
    random_state=42,
    stratify=account_labels.values
)

test_df = df[
    df["account_id"].isin(test_accounts)
].copy()

X_test = test_df[feature_columns]
y_test = test_df["is_suspicious"]

print("Calculating permutation importance...")

result = permutation_importance(
    model,
    X_test,
    y_test,
    n_repeats=10,
    random_state=42,
    scoring="average_precision",
    n_jobs=-1
)

importance_df = pd.DataFrame({
    "feature": feature_columns,
    "importance_mean": result.importances_mean,
    "importance_std": result.importances_std
})

importance_df = importance_df.sort_values(
    "importance_mean",
    ascending=False
)

print("\n======================================")
print(" IDENTITY MODEL FEATURE IMPORTANCE")
print("======================================")

print(
    importance_df.round(5).to_string(index=False)
)

OUTPUT_PATH = (
    BASE_DIR
    / "evaluation"
    / "identity_event_feature_importance.csv"
)

importance_df.to_csv(
    OUTPUT_PATH,
    index=False
)

print("\nSaved to:")
print(OUTPUT_PATH)

print("\nInspection completed!")
