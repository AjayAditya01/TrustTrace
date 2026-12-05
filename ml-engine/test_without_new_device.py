
import pandas as pd
from pathlib import Path

from sklearn.model_selection import train_test_split
from sklearn.ensemble import RandomForestClassifier

from sklearn.metrics import (
    precision_score,
    recall_score,
    f1_score,
    average_precision_score,
    confusion_matrix
)

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = (
    BASE_DIR
    / "dataset"
    / "processed"
    / "identity_event_features.csv"
)

df = pd.read_csv(DATA_PATH)

excluded = [
    "event_id",
    "account_id",
    "timestamp",
    "event_type",
    "scenario",
    "is_suspicious",
    "previous_event_timestamp",
    "is_new_device"
]

features = [
    col for col in df.columns
    if col not in excluded
]

X = df[features]
y = df["is_suspicious"]

# Reproduce the original account-level split.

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

train_mask = df["account_id"].isin(train_accounts)
test_mask = df["account_id"].isin(test_accounts)

X_train = X.loc[train_mask]
X_test = X.loc[test_mask]

y_train = y.loc[train_mask]
y_test = y.loc[test_mask]

# Train without the new-device feature.

model = RandomForestClassifier(
    n_estimators=300,
    max_depth=12,
    min_samples_leaf=2,
    class_weight="balanced",
    random_state=42,
    n_jobs=-1
)

print("Training Random Forest without is_new_device...")

model.fit(X_train, y_train)

predictions = model.predict(X_test)

probabilities = model.predict_proba(X_test)[:, 1]

print("\n======================================")
print(" MODEL WITHOUT NEW DEVICE")
print("======================================")

print(
    "Precision:",
    round(precision_score(y_test, predictions), 4)
)

print(
    "Recall:",
    round(recall_score(y_test, predictions), 4)
)

print(
    "F1-score:",
    round(f1_score(y_test, predictions), 4)
)

print(
    "Average precision:",
    round(average_precision_score(y_test, probabilities), 4)
)

print("\nConfusion matrix:")
print(confusion_matrix(y_test, predictions))

print("\nExperiment completed!")
