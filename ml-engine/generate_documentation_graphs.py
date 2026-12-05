
import pandas as pd
import matplotlib.pyplot as plt
import numpy as np
from pathlib import Path

# ==================================================
# TRUSTTRACE - ACADEMIC GRAPH GENERATOR
# ==================================================

BASE_DIR = Path(__file__).resolve().parent
EVAL_DIR = BASE_DIR / "evaluation"
OUTPUT_DIR = EVAL_DIR / "graphs"

OUTPUT_DIR.mkdir(parents=True, exist_ok=True)

# Academic-style Matplotlib configuration
plt.rcParams.update({
    "font.family": "serif",
    "font.size": 11,
    "axes.titlesize": 14,
    "axes.labelsize": 11,
    "xtick.labelsize": 10,
    "ytick.labelsize": 10,
    "figure.dpi": 120,
    "savefig.dpi": 300,
    "savefig.bbox": "tight",
    "axes.spines.top": False,
    "axes.spines.right": False,
    "axes.grid": True,
    "grid.alpha": 0.25,
    "grid.linestyle": "--"
})


def load_csv(filename):
    """Load an evaluation CSV and report missing files."""

    path = EVAL_DIR / filename

    if not path.exists():
        raise FileNotFoundError(
            f"Required file not found: {path}"
        )

    return pd.read_csv(path)


def save_graph(fig, filename):
    """Save graph as a high-resolution PNG."""

    output_path = OUTPUT_DIR / filename

    fig.savefig(
        output_path,
        format="png",
        dpi=300,
        bbox_inches="tight"
    )

    plt.close(fig)

    print("Saved:", output_path)


# ==================================================
# GRAPH 1: GLOBAL FEATURE IMPORTANCE
# ==================================================

def plot_feature_importance():

    data = load_csv("feature_importance.csv")

    data = data.sort_values(
        "importance",
        ascending=True
    )

    fig, ax = plt.subplots(figsize=(10, 6))

    bars = ax.barh(
        data["feature"],
        data["importance"]
    )

    ax.set_title(
        "Global Feature Importance in Isolation Forest",
        pad=15,
        fontweight="bold"
    )

    ax.set_xlabel(
        "Mean Absolute Change in Anomaly Score"
    )

    ax.set_ylabel("Behavioural Features")

    for bar, value in zip(
        bars,
        data["importance"]
    ):
        ax.text(
            value,
            bar.get_y() + bar.get_height() / 2,
            f" {value:.5f}",
            va="center",
            fontsize=9
        )

    fig.tight_layout()

    save_graph(
        fig,
        "01_feature_importance.png"
    )


# ==================================================
# GRAPH 2: MODEL COMPARISON
# ==================================================

def plot_model_comparison():

    data = load_csv("model_comparison.csv")

    fig, axes = plt.subplots(
        1, 2,
        figsize=(11, 5)
    )

    # Detection rate
    bars = axes[0].bar(
        data["model"],
        data["anomaly_percentage"]
    )

    axes[0].set_title(
        "Anomaly Detection Rate",
        fontweight="bold"
    )

    axes[0].set_ylabel("Anomalies Detected (%)")

    axes[0].tick_params(
        axis="x",
        rotation=15
    )

    for bar, value in zip(
        bars,
        data["anomaly_percentage"]
    ):
        axes[0].text(
            bar.get_x() + bar.get_width() / 2,
            bar.get_height(),
            f"{value:.2f}%",
            ha="center",
            va="bottom"
        )

    # Training time
    bars = axes[1].bar(
        data["model"],
        data["training_time_seconds"]
    )

    axes[1].set_title(
        "Model Training Time",
        fontweight="bold"
    )

    axes[1].set_ylabel("Time (seconds)")

    axes[1].tick_params(
        axis="x",
        rotation=15
    )

    for bar, value in zip(
        bars,
        data["training_time_seconds"]
    ):
        axes[1].text(
            bar.get_x() + bar.get_width() / 2,
            bar.get_height(),
            f"{value:.2f}s",
            ha="center",
            va="bottom"
        )

    fig.suptitle(
        "Comparison of Anomaly Detection Models",
        fontsize=15,
        fontweight="bold"
    )

    fig.tight_layout()

    save_graph(
        fig,
        "02_model_comparison.png"
    )


# ==================================================
# GRAPH 3: THRESHOLD SENSITIVITY
# ==================================================

def plot_threshold_sensitivity():

    data = load_csv("threshold_comparison.csv")

    data = data.sort_values("threshold")

    fig, ax = plt.subplots(figsize=(9, 5))

    ax.plot(
        data["threshold"],
        data["anomaly_percentage"],
        marker="o",
        markersize=8,
        linewidth=2
    )

    ax.set_title(
        "Effect of Decision Threshold on Anomaly Detection",
        pad=15,
        fontweight="bold"
    )

    ax.set_xlabel("Decision Threshold")
    ax.set_ylabel("Anomaly Detection Rate (%)")

    ax.set_xticks(data["threshold"])

    for _, row in data.iterrows():

        ax.annotate(
            f'{row["anomaly_percentage"]:.2f}%',
            (
                row["threshold"],
                row["anomaly_percentage"]
            ),
            xytext=(0, 10),
            textcoords="offset points",
            ha="center"
        )

    fig.tight_layout()

    save_graph(
        fig,
        "03_threshold_sensitivity.png"
    )


# ==================================================
# GRAPH 4: ANOMALY SCORE DISTRIBUTION
# ==================================================

def plot_anomaly_score_distribution():

    data = load_csv("unseen_user_predictions.csv")

    required = {
        "anomaly_score",
        "anomaly_status"
    }

    if not required.issubset(data.columns):
        raise ValueError(
            "unseen_user_predictions.csv must contain "
            "'anomaly_score' and 'anomaly_status'."
        )

    normal = data.loc[
        data["anomaly_status"] == "Normal",
        "anomaly_score"
    ].dropna()

    anomaly = data.loc[
        data["anomaly_status"] == "Anomaly",
        "anomaly_score"
    ].dropna()

    fig, ax = plt.subplots(figsize=(10, 6))

    bins = np.histogram_bin_edges(
        data["anomaly_score"].dropna(),
        bins=40
    )

    ax.hist(
        normal,
        bins=bins,
        alpha=0.65,
        label="Normal observations"
    )

    ax.hist(
        anomaly,
        bins=bins,
        alpha=0.65,
        label="Anomalous observations"
    )

    ax.axvline(
        0,
        linestyle="--",
        linewidth=1.5,
        label="Isolation Forest decision boundary"
    )

    ax.set_title(
        "Distribution of Anomaly Scores on Unseen Users",
        pad=15,
        fontweight="bold"
    )

    ax.set_xlabel("Isolation Forest Decision Score")
    ax.set_ylabel("Number of Observations")

    ax.legend()

    fig.tight_layout()

    save_graph(
        fig,
        "04_anomaly_score_distribution.png"
    )


# ==================================================
# GRAPH 5: GENERALIZATION COMPARISON
# ==================================================

def plot_generalization_comparison():

    time_data = load_csv(
        "unseen_test_predictions.csv"
    )

    user_data = load_csv(
        "unseen_user_predictions.csv"
    )

    def anomaly_rate(data):

        if "anomaly_status" not in data.columns:
            raise ValueError(
                "Prediction CSV is missing anomaly_status."
            )

        return (
            data["anomaly_status"] == "Anomaly"
        ).mean() * 100

    time_rate = anomaly_rate(time_data)
    user_rate = anomaly_rate(user_data)

    labels = [
        "Time-based\nunseen dates",
        "User-based\nunseen users"
    ]

    values = [
        time_rate,
        user_rate
    ]

    fig, ax = plt.subplots(figsize=(8, 5))

    bars = ax.bar(
        labels,
        values,
        width=0.5
    )

    ax.set_title(
        "Generalization Evaluation",
        pad=15,
        fontweight="bold"
    )

    ax.set_ylabel("Anomaly Detection Rate (%)")

    for bar, value in zip(bars, values):

        ax.text(
            bar.get_x() + bar.get_width() / 2,
            bar.get_height(),
            f"{value:.2f}%",
            ha="center",
            va="bottom"
        )

    fig.tight_layout()

    save_graph(
        fig,
        "05_generalization_comparison.png"
    )


# ==================================================
# MAIN EXECUTION
# ==================================================

def main():

    print("\n======================================")
    print(" TRUSTTRACE DOCUMENTATION GRAPH MAKER")
    print("======================================\n")

    graph_functions = [
        plot_feature_importance,
        plot_model_comparison,
        plot_threshold_sensitivity,
        plot_anomaly_score_distribution,
        plot_generalization_comparison
    ]

    for function in graph_functions:

        print("\nGenerating:", function.__name__)

        function()

    print("\n======================================")
    print(" ALL GRAPHS GENERATED SUCCESSFULLY!")
    print("======================================")

    print("\nOutput folder:")
    print(OUTPUT_DIR)


if __name__ == "__main__":
    main()
