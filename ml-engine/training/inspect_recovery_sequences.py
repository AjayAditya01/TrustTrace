
from pathlib import Path
import pandas as pd

BASE_DIR = Path(__file__).resolve().parents[1]

DATA_PATH = (
    BASE_DIR / "dataset" / "processed" /
    "identity_temporal_features.csv"
)

df = pd.read_csv(DATA_PATH)
df["timestamp"] = pd.to_datetime(df["timestamp"])

# Get every account that has a recovery takeover event
recovery_accounts = df.loc[
    df["scenario"] == "recovery_takeover",
    "account_id"
].unique()

print("\n======================================")
print(" RECOVERY TAKEOVER EVENT SEQUENCES")
print("======================================")

print("Recovery takeover accounts:", len(recovery_accounts))

for account in recovery_accounts[:10]:

    account_events = df[
        df["account_id"] == account
    ].sort_values("timestamp")

    print("\n--------------------------------------")
    print("Account:", account)
    print("--------------------------------------")

    display_columns = [
        "timestamp",
        "event_type",
        "scenario",
        "is_suspicious",
        "is_new_device",
        "failed_login_attempts",
        "password_reset_24h",
        "recovery_change_24h",
        "profile_change_24h"
    ]

    print(
        account_events[display_columns]
        .tail(8)
        .to_string(index=False)
    )

print("\nSequence inspection completed!")
