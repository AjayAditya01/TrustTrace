
import pandas as pd
from pathlib import Path

from sklearn.metrics import (
    precision_score,
    recall_score,
    f1_score
)

BASE_DIR = Path(__file__).resolve().parent

DATA_PATH = (
    BASE_DIR
    / "evaluation"
    / "identity_event_test_predictions.csv"
)

df = pd.read_csv(DATA_PATH)

print("\n======================================")
print(" SCENARIO PERFORMANCE ANALYSIS")
print("======================================")

attacks = df[df["is_suspicious"] == 1].copy()

attacks["correctly_detected"] = (
    attacks["predicted_suspicious"] == 1
).astype(int)

print("\nDetection by attack scenario:\n")

scenario_results = attacks.groupby("scenario").agg(
    total_attacks=("is_suspicious", "count"),
    detected=("correctly_detected", "sum")
)

scenario_results["missed"] = (
    scenario_results["total_attacks"]
    - scenario_results["detected"]
)

scenario_results["recall"] = (
    scenario_results["detected"]
    / scenario_results["total_attacks"]
)

print(scenario_results.round(4).to_string())

print("\nDetection by event type:\n")

event_results = attacks.groupby("event_type").agg(
    total_attacks=("is_suspicious", "count"),
    detected=("correctly_detected", "sum")
)

event_results["recall"] = (
    event_results["detected"]
    / event_results["total_attacks"]
)

print(event_results.round(4).to_string())

print("\nDetection by attack position:\n")

# Every affected account has four suspicious events.
# Recover their chronological position.

attacks["timestamp"] = pd.to_datetime(
    attacks["timestamp"]
)

attacks = attacks.sort_values(
    ["account_id", "timestamp"]
)

attacks["attack_position"] = (
    attacks.groupby("account_id").cumcount() + 1
)

position_results = attacks.groupby(
    "attack_position"
).agg(
    total=("is_suspicious", "count"),
    detected=("correctly_detected", "sum")
)

position_results["recall"] = (
    position_results["detected"]
    / position_results["total"]
)

print(position_results.round(4).to_string())

print("\nScenario inspection completed!")
