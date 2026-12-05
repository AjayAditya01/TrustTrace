
from live_feature_processor import calculate_temporal_features


history = [
    {
        "timestamp": "2026-11-20T10:00:00",
        "event_type": "login",
        "failed_login_attempts": 2
    },
    {
        "timestamp": "2026-11-20T11:00:00",
        "event_type": "password_reset",
        "failed_login_attempts": 0
    },
    {
        "timestamp": "2026-11-21T10:00:00",
        "event_type": "recovery_change",
        "failed_login_attempts": 1
    }
]

current_event = {
    "timestamp": "2026-11-21T12:00:00"
}

result = calculate_temporal_features(
    current_event,
    history
)

print("TEMPORAL FEATURE TEST")
print("=====================")

for feature, value in result.items():
    print(f"{feature}: {value}")
