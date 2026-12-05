
from pathlib import Path
import pandas as pd

from sklearn.model_selection import train_test_split

BASE_DIR = Path(__file__).resolve().parents[1]

DATA_PATH = (
    BASE_DIR / "dataset" / "processed" /
    "identity_temporal_features.csv"
)

df = pd.read_csv(DATA_PATH)
df["timestamp"] = pd.to_datetime(df["timestamp"])

df = df.sort_values(["account_id", "timestamp"]).copy()

# Rule 1: Password reset followed by recovery change
df["previous_password_reset"] = (
    df["timestamp"]
    .where(df["event_type"] == "password_reset")
    .groupby(df["account_id"])
    .ffill()
)

df["hours_since_reset"] = (
    df["timestamp"] - df["previous_password_reset"]
).dt.total_seconds() / 3600

df["rule_reset_recovery"] = (
    (df["event_type"] == "recovery_change") &
    df["hours_since_reset"].between(0, 48)
).astype(int)

# Rule 2: Recovery change followed by profile change
df["previous_recovery"] = (
    df["timestamp"]
    .where(df["event_type"] == "recovery_change")
    .groupby(df["account_id"])
    .ffill()
)

df["hours_since_recovery"] = (
    df["timestamp"] - df["previous_recovery"]
).dt.total_seconds() / 3600

df["rule_recovery_profile"] = (
    (df["event_type"] == "profile_change") &
    df["hours_since_recovery"].between(0, 48)
).astype(int)

# Account-level labels
account_labels = df.groupby("account_id")["is_suspicious"].max()

train_accounts, test_accounts = train_test_split(
    account_labels.index,
    test_size=0.20,
    random_state=42,
    stratify=account_labels.values
)

# Evaluate only test accounts
test_df = df[df["account_id"].isin(test_accounts)]

account_results = test_df.groupby("account_id").agg(
    actual=("is_suspicious", "max"),
    rule_1=("rule_reset_recovery", "max"),
    rule_2=("rule_recovery_profile", "max")
)

account_results["combined_rule"] = (
    (account_results["rule_1"] == 1) |
    (account_results["rule_2"] == 1)
).astype(int)

def evaluate(name, predictions):

    actual = account_results["actual"]

    tp = int(((predictions == 1) & (actual == 1)).sum())
    fp = int(((predictions == 1) & (actual == 0)).sum())
    fn = int(((predictions == 0) & (actual == 1)).sum())
    tn = int(((predictions == 0) & (actual == 0)).sum())

    precision = tp / (tp + fp) if tp + fp else 0
    recall = tp / (tp + fn) if tp + fn else 0

    print(f"\n{name}")
    print("TP:", tp)
    print("FP:", fp)
    print("FN:", fn)
    print("TN:", tn)
    print(f"Precision: {precision:.4f}")
    print(f"Recall: {recall:.4f}")

print("\n======================================")
print(" SEQUENCE DETECTOR EVALUATION")
print("======================================")

print("Training accounts:", len(train_accounts))
print("Testing accounts:", len(test_accounts))

evaluate("Rule 1: Reset -> Recovery", account_results["rule_1"])
evaluate("Rule 2: Recovery -> Profile", account_results["rule_2"])
evaluate("Combined sequence detector", account_results["combined_rule"])

print("\nEvaluation completed!")
