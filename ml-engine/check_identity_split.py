
import pandas as pd
from pathlib import Path
from sklearn.model_selection import train_test_split

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = (
    BASE_DIR
    / "dataset"
    / "processed"
    / "identity_event_features.csv"
)

df = pd.read_csv(DATA_PATH)

# Determine whether each account ever has a suspicious event.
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

train_set = set(train_accounts)
test_set = set(test_accounts)

print("\n========== ACCOUNT SPLIT CHECK ==========")

print("Total accounts:", len(account_labels))
print("Training accounts:", len(train_set))
print("Testing accounts:", len(test_set))

print("Account overlap:", len(train_set & test_set))

print(
    "Training attacked accounts:",
    int(account_labels.loc[list(train_set)].sum())
)

print(
    "Testing attacked accounts:",
    int(account_labels.loc[list(test_set)].sum())
)

print("\nSplit validation:")

assert len(train_set & test_set) == 0
assert len(train_set) + len(test_set) == len(account_labels)

print("PASS: No account leakage between splits.")