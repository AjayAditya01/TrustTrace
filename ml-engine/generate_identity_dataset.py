
import pandas as pd
import numpy as np
from pathlib import Path
import uuid

# ==========================================
# TRUSTTRACE IDENTITY DATA GENERATOR V2
# ==========================================

BASE_DIR = Path(__file__).resolve().parent

OUTPUT_DIR = BASE_DIR / "dataset" / "synthetic"
OUTPUT_DIR.mkdir(parents=True, exist_ok=True)

OUTPUT_PATH = OUTPUT_DIR / "identity_events.csv"

rng = np.random.default_rng(42)

# ==========================================
# CONFIGURATION
# ==========================================

TOTAL_USERS = 1000
EVENTS_PER_USER = 20
ATTACK_PROBABILITY = 0.08

ATTACK_SCENARIOS = [
    "new_device_foreign_login",
    "credential_stuffing",
    "recovery_takeover",
    "suspicious_password_reset"
]

NORMAL_EVENT_TYPES = [
    "login",
    "password_reset",
    "recovery_change",
    "profile_change"
]

NORMAL_EVENT_PROBABILITIES = [0.88, 0.06, 0.03, 0.03]

ATTACK_EVENT_SEQUENCES = {
    "new_device_foreign_login": [
        "login", "login", "login", "login"
    ],
    "credential_stuffing": [
        "login", "login", "login", "login"
    ],
    "recovery_takeover": [
        "password_reset",
        "recovery_change",
        "profile_change",
        "login"
    ],
    "suspicious_password_reset": [
        "login",
        "password_reset",
        "login",
        "profile_change"
    ]
}

records = []

start_date = pd.Timestamp("2026-01-01")

# ==========================================
# HELPER FUNCTIONS
# ==========================================

def random_score(alpha, beta):
    """Generate a score between 0 and 1."""
    return round(float(rng.beta(alpha, beta)), 3)


def generate_timestamp(previous_timestamp):
    """Generate realistic intervals between events."""

    hours_gap = int(rng.integers(8, 49))

    return previous_timestamp + pd.Timedelta(
        hours=hours_gap
    )


def rolling_24h(group, source_column):
    """
    Calculate a real rolling 24-hour count.
    Includes the current event.
    """

    times = group["timestamp"].to_numpy(
        dtype="datetime64[ns]"
    )

    values = group[source_column].to_numpy(dtype=float)

    cumulative = np.cumsum(values)

    result = []

    for index, current_time in enumerate(times):

        window_start = current_time - np.timedelta64(24, "h")

        start_index = np.searchsorted(
            times,
            window_start,
            side="left"
        )

        total = cumulative[index]

        if start_index > 0:
            total -= cumulative[start_index - 1]

        result.append(int(total))

    return result


# ==========================================
# GENERATE ACCOUNT ACTIVITY
# ==========================================

print("Generating TrustTrace identity events...")

for user_number in range(TOTAL_USERS):

    account_id = f"USER_{user_number + 1:04d}"

    # Randomly select accounts for attack simulation.
    attacked = rng.random() < ATTACK_PROBABILITY

    attack_scenario = None

    if attacked:
        attack_scenario = rng.choice(ATTACK_SCENARIOS)

    account_start = start_date + pd.Timedelta(
        days=int(rng.integers(0, 30))
    )

    current_timestamp = account_start

    # Simulated login before the recorded history.
    last_login = account_start - pd.Timedelta(
        days=int(rng.integers(1, 8))
    )

    # Attack intensity:
    # Most attacks are subtle, some moderate, few strong.
    attack_strength = rng.choice(
        ["subtle", "moderate", "strong"],
        p=[0.60, 0.30, 0.10]
    )

    for event_number in range(EVENTS_PER_USER):

        if event_number > 0:
            current_timestamp = generate_timestamp(
                current_timestamp
            )

        is_attack_event = (
            attacked
            and event_number >= EVENTS_PER_USER - 4
        )

        # ==================================
        # EVENT TYPE
        # ==================================

        if is_attack_event:

            sequence = ATTACK_EVENT_SEQUENCES[
                attack_scenario
            ]

            event_type = sequence[
                event_number - (EVENTS_PER_USER - 4)
            ]

        else:

            event_type = rng.choice(
                NORMAL_EVENT_TYPES,
                p=NORMAL_EVENT_PROBABILITIES
            )

        # ==================================
        # NORMAL BASELINE BEHAVIOUR
        # ==================================

        is_new_device = int(rng.random() < 0.06)

        is_new_country = int(rng.random() < 0.015)

        failed_login_attempts = int(
            rng.choice(
                [0, 1, 2, 3],
                p=[0.84, 0.11, 0.04, 0.01]
            )
        )

        ip_risk_score = random_score(2, 10)

        device_trust_score = random_score(9, 2)

        geo_velocity = round(
            float(rng.uniform(0, 120)),
            2
        )

        mfa_success = int(rng.random() < 0.97)

        # Legitimate unusual behaviour.
        # New devices and travel are not automatically attacks.

        if is_new_device:
            device_trust_score = random_score(4, 4)

        if is_new_country:
            geo_velocity = round(
                float(rng.uniform(200, 2500)),
                2
            )

            ip_risk_score = random_score(3, 7)

        # Occasionally, normal users experience
        # multiple failed attempts or unusual IP scores.

        if rng.random() < 0.025:
            failed_login_attempts += int(
                rng.integers(2, 5)
            )

        if rng.random() < 0.02:
            ip_risk_score = random_score(5, 4)

        # Normal event flags.
        password_reset_flag = int(
            event_type == "password_reset"
        )

        recovery_change_flag = int(
            event_type == "recovery_change"
        )

        profile_change_flag = int(
            event_type == "profile_change"
        )

        # Each event has its own session activity.
        login_session = int(event_type == "login")

        is_suspicious = 0
        scenario = "normal"

        # ==================================
        # ATTACK SCENARIOS
        # ==================================

        if is_attack_event:

            is_suspicious = 1
            scenario = attack_scenario

            # Subtle, moderate and strong attacks
            # have overlapping feature distributions.

            if attack_strength == "subtle":
                signal_probability = 0.35
                risk_range = (0.25, 0.65)

            elif attack_strength == "moderate":
                signal_probability = 0.65
                risk_range = (0.45, 0.85)

            else:
                signal_probability = 0.90
                risk_range = (0.65, 0.98)

            # Shared attack signals.

            if rng.random() < signal_probability:
                is_new_device = 1

                device_trust_score = random_score(2, 5)

            if rng.random() < signal_probability:
                ip_risk_score = round(
                    float(rng.uniform(*risk_range)),
                    3
                )

            if rng.random() < signal_probability:
                mfa_success = 0

            # Scenario-specific signals.

            if attack_scenario == "new_device_foreign_login":

                event_type = "login"
                login_session = 1

                is_new_device = 1

                if rng.random() < signal_probability:
                    is_new_country = 1

                    geo_velocity = round(
                        float(rng.uniform(300, 5000)),
                        2
                    )

            elif attack_scenario == "credential_stuffing":

                event_type = "login"
                login_session = 1

                if attack_strength == "subtle":
                    failed_login_attempts = int(
                        rng.integers(2, 6)
                    )

                elif attack_strength == "moderate":
                    failed_login_attempts = int(
                        rng.integers(4, 10)
                    )

                else:
                    failed_login_attempts = int(
                        rng.integers(8, 16)
                    )

            elif attack_scenario == "recovery_takeover":

                if event_type == "recovery_change":
                    recovery_change_flag = 1

                if event_type == "password_reset":
                    password_reset_flag = 1

                if rng.random() < signal_probability:
                    failed_login_attempts += int(
                        rng.integers(1, 4)
                    )

            elif attack_scenario == "suspicious_password_reset":

                if event_type == "password_reset":
                    password_reset_flag = 1

                if rng.random() < signal_probability:
                    failed_login_attempts += int(
                        rng.integers(1, 4)
                    )

            # Ensure event-type flags match the final event type.

            password_reset_flag = int(
                event_type == "password_reset"
            )

            recovery_change_flag = int(
                event_type == "recovery_change"
            )

            profile_change_flag = int(
                event_type == "profile_change"
            )

        # ==================================
        # LOGIN HISTORY
        # ==================================

        days_since_last_login = max(
            0,
            (current_timestamp - last_login).total_seconds()
            / 86400
        )

        days_since_last_login = round(
            float(days_since_last_login),
            3
        )

        if event_type == "login":
            last_login = current_timestamp

        # ==================================
        # STORE EVENT
        # ==================================

        records.append({

            "event_id": str(uuid.uuid4()),

            "account_id": account_id,

            "timestamp": current_timestamp,

            "event_type": event_type,

            "hour": current_timestamp.hour,

            "is_new_device": is_new_device,

            "is_new_country": is_new_country,

            # Raw event-level counts.
            # Rolling 24-hour features are calculated later.
            "failed_login_attempts": failed_login_attempts,

            "password_reset_event": password_reset_flag,

            "recovery_change_event": recovery_change_flag,

            "profile_change_event": profile_change_flag,

            "login_session": login_session,

            "ip_risk_score": ip_risk_score,

            "device_trust_score": device_trust_score,

            "geo_velocity_kmh": geo_velocity,

            "mfa_success": mfa_success,

            "days_since_last_login": days_since_last_login,

            "scenario": scenario,

            "is_suspicious": is_suspicious

        })


# ==========================================
# CREATE DATAFRAME
# ==========================================

df = pd.DataFrame(records)

df = df.sort_values(
    ["account_id", "timestamp"]
).reset_index(drop=True)

# ==========================================
# CALCULATE REAL 24-HOUR FEATURES
# ==========================================

print("Calculating rolling 24-hour features...")

df["failed_attempts_24h"] = 0
df["password_reset_24h"] = 0
df["recovery_change_24h"] = 0
df["profile_change_24h"] = 0
df["sessions_24h"] = 0

rolling_features = {
    "failed_login_attempts": "failed_attempts_24h",
    "password_reset_event": "password_reset_24h",
    "recovery_change_event": "recovery_change_24h",
    "profile_change_event": "profile_change_24h",
    "login_session": "sessions_24h"
}

for account_id, group in df.groupby("account_id", sort=False):

    for source_column, target_column in rolling_features.items():

        df.loc[group.index, target_column] = rolling_24h(
            group,
            source_column
        )

# ==========================================
# FINAL DATASET
# ==========================================

df = df.drop(columns=[
    "password_reset_event",
    "recovery_change_event",
    "profile_change_event",
    "login_session"
])

df.to_csv(
    OUTPUT_PATH,
    index=False
)

# ==========================================
# DATASET SUMMARY
# ==========================================

print("\n======================================")
print(" TRUSTTRACE IDENTITY DATASET V2")
print("======================================")

print("Total events:", len(df))

print("Unique accounts:", df["account_id"].nunique())

print("\nEvent labels:")

print(
    df["is_suspicious"].value_counts().rename(
        index={
            0: "Normal",
            1: "Suspicious"
        }
    )
)

print("\nScenario distribution:")

print(df["scenario"].value_counts())

print("\nEvent type distribution:")

print(df["event_type"].value_counts())

print("\nSuspicious accounts:")

print(
    df.groupby("account_id")["is_suspicious"]
    .max()
    .sum()
)

print("\nMissing values:", df.isnull().sum().sum())

print("\nSaved dataset to:")
print(OUTPUT_PATH)

print("\nIdentity dataset generation completed!")
print("======================================")
