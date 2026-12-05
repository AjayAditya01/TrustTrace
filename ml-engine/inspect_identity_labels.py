
import pandas as pd
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = (
    BASE_DIR
    / "dataset"
    / "synthetic"
    / "identity_events.csv"
)

df = pd.read_csv(DATA_PATH)

print("\n========== IDENTITY LABEL INSPECTION ==========\n")

# Event-level labels
print("Total events:", len(df))
print("Suspicious events:", df["is_suspicious"].sum())
print("Normal events:", (df["is_suspicious"] == 0).sum())

# Account-level labels
account_labels = df.groupby("account_id")["is_suspicious"].max()

print("\nTotal accounts:", len(account_labels))
print("Suspicious accounts:", account_labels.sum())
print("Normal accounts:", (account_labels == 0).sum())

# Scenario breakdown
print("\nScenario breakdown:")
print(df["scenario"].value_counts().to_string())

# Suspicious accounts by scenario
print("\nSuspicious accounts by scenario:")

suspicious = df[df["is_suspicious"] == 1]

print(
    suspicious.groupby("scenario")["account_id"]
    .nunique()
    .to_string()
)

# Check how many events are suspicious per account
print("\nSuspicious events per affected account:")

print(
    suspicious.groupby("account_id")
    .size()
    .value_counts()
    .sort_index()
    .to_string()
)

print("\nInspection completed!")
