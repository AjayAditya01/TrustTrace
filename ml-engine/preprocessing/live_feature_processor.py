
import pandas as pd


def calculate_temporal_features(current_event, history):
    """
    Calculate the 7 historical features using only
    events occurring before the current event.

    current_event: dictionary containing the incoming event.
    history: list of earlier events belonging to the same account.
    """

    current_time = pd.to_datetime(current_event["timestamp"])

    history_df = pd.DataFrame(history)

    if history_df.empty:
        history_df = pd.DataFrame(
            columns=[
                "timestamp",
                "event_type",
                "failed_login_attempts"
            ]
        )

    else:
        history_df["timestamp"] = pd.to_datetime(
            history_df["timestamp"]
        )

        # Strictly exclude current and future events.
        history_df = history_df[
            history_df["timestamp"] < current_time
        ]

    # Calculate historical windows.
    previous_24h = history_df[
        history_df["timestamp"] >=
        current_time - pd.Timedelta(hours=24)
    ]

    previous_72h = history_df[
        history_df["timestamp"] >=
        current_time - pd.Timedelta(hours=72)
    ]

    previous_7d = history_df[
        history_df["timestamp"] >=
        current_time - pd.Timedelta(days=7)
    ]

    # Calculate historical feature values.
    features = {

        "failed_attempts_previous_24h":
            int(previous_24h["failed_login_attempts"].sum()),

        "failed_attempts_previous_72h":
            int(previous_72h["failed_login_attempts"].sum()),

        "recovery_changes_previous_7d":
            int((previous_7d["event_type"] == "recovery_change").sum()),

        "password_resets_previous_7d":
            int((previous_7d["event_type"] == "password_reset").sum()),

        "profile_changes_previous_7d":
            int((previous_7d["event_type"] == "profile_change").sum()),

        "events_previous_24h":
            int(len(previous_24h)),

        "events_previous_7d":
            int(len(previous_7d))
    }

    return features
