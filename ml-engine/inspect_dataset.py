
# ============================================================
# TRUSTTRACE - ML DATASET PROCESSING PIPELINE
# Person 2: Machine Learning Development
# Dataset: CERT Insider Threat Test Dataset r4.2
# ============================================================

import pandas as pd
import matplotlib.pyplot as plt
from pathlib import Path


# ============================================================
# 1. CONFIGURATION
# ============================================================

FILE_PATH = Path(r"D:\TrustTraceData\raw\r4.2\file.csv")
LABELS_PATH = Path(r"D:\TrustTraceData\raw\answers\insiders.csv")
OUTPUT_FOLDER = Path(r"D:\TrustTraceData\processed")

OUTPUT_FOLDER.mkdir(parents=True, exist_ok=True)

BASIC_OUTPUT = OUTPUT_FOLDER / "daily_features.csv"
ENHANCED_OUTPUT = OUTPUT_FOLDER / "daily_features_enhanced.csv"

HOURLY_GRAPH = OUTPUT_FOLDER / "hourly_activity.png"
DAILY_GRAPH = OUTPUT_FOLDER / "daily_activity_distribution.png"


# ============================================================
# 2. LOAD DATASETS
# ============================================================

df = pd.read_csv(FILE_PATH, parse_dates=["date"])
labels = pd.read_csv(LABELS_PATH, dtype=str)

df["date"] = pd.to_datetime(df["date"])


# ============================================================
# 3. DATASET EXPLORATION
# ============================================================

total_records = len(df)
unique_users = df["user"].nunique()
unique_computers = df["pc"].nunique()

date_start = df["date"].min()
date_end = df["date"].max()

records_sorted = df["date"].is_monotonic_increasing
missing_activity_values = int(df.isnull().sum().sum())

activity_per_user = df["user"].value_counts()
average_activity = activity_per_user.mean()

df["hour"] = df["date"].dt.hour

hourly_activity = df["hour"].value_counts().sort_index()

after_hours = df[
    (df["hour"] < 8) | (df["hour"] >= 18)
]

after_hours_count = len(after_hours)
after_hours_percentage = (
    after_hours_count / total_records * 100
)


# ============================================================
# 4. DAILY ACTIVITY ANALYSIS
# ============================================================

df["date_only"] = df["date"].dt.date

daily_activity = (
    df.groupby(["user", "date_only"])
    .size()
    .reset_index(name="activity_count")
)

total_user_days = len(daily_activity)

daily_activity_mean = daily_activity["activity_count"].mean()
daily_activity_std = daily_activity["activity_count"].std()

# Individual user baseline exploration

user_stats = daily_activity.groupby("user")["activity_count"].agg(
    ["count", "mean", "std", "max"]
)

user_stats["threshold"] = (
    user_stats["mean"] + 2 * user_stats["std"]
)

daily_with_threshold = daily_activity.join(
    user_stats["threshold"],
    on="user"
)

daily_with_threshold["is_unusual"] = (
    daily_with_threshold["activity_count"]
    > daily_with_threshold["threshold"]
)

unusual_days_count = int(
    daily_with_threshold["is_unusual"].sum()
)


# ============================================================
# 5. GENERATE HOURLY ACTIVITY GRAPH
# ============================================================

plt.figure(figsize=(12, 5))

hourly_activity.plot(kind="bar")

plt.title("TrustTrace - File Activity by Hour")
plt.xlabel("Hour of Day")
plt.ylabel("Number of Activities")
plt.xticks(rotation=0)
plt.tight_layout()

plt.savefig(HOURLY_GRAPH, dpi=150)
plt.close()


# ============================================================
# 6. GENERATE DAILY ACTIVITY GRAPH
# ============================================================

plt.figure(figsize=(10, 5))

plt.hist(
    daily_activity["activity_count"],
    bins=30,
    edgecolor="black"
)

plt.title("TrustTrace - Daily Activity Distribution")
plt.xlabel("Activities per User-Day")
plt.ylabel("Number of User-Days")
plt.tight_layout()

plt.savefig(DAILY_GRAPH, dpi=150)
plt.close()


# ============================================================
# 7. INCIDENT LABEL VALIDATION
# ============================================================

labels["start_parsed"] = pd.to_datetime(
    labels["start"],
    format="mixed",
    errors="coerce"
)

labels["end_parsed"] = pd.to_datetime(
    labels["end"],
    format="mixed",
    errors="coerce"
)

valid_labels = labels.dropna(
    subset=["start_parsed", "end_parsed"]
).copy()

invalid_labels = labels[
    labels["start_parsed"].isna()
    | labels["end_parsed"].isna()
].copy()

r42_labels = valid_labels[
    valid_labels["dataset"].astype(str).str.strip() == "4.2"
].copy()

invalid_start_dates = int(
    labels["start_parsed"].isna().sum()
)

invalid_end_dates = int(
    labels["end_parsed"].isna().sum()
)


# ============================================================
# 8. INCIDENT ACTIVITY OVERLAP
# ============================================================

overlap_results = []

for _, incident in r42_labels.iterrows():

    user_activity = df[
        df["user"] == incident["user"]
    ]

    matching_activity = user_activity[
        (user_activity["date"] >= incident["start_parsed"])
        & (user_activity["date"] <= incident["end_parsed"])
    ]

    overlap_results.append({
        "user": incident["user"],
        "scenario": incident["scenario"],
        "start": incident["start_parsed"],
        "end": incident["end_parsed"],
        "matching_events": len(matching_activity)
    })

overlap_df = pd.DataFrame(overlap_results)

matching_incidents = int(
    (overlap_df["matching_events"] > 0).sum()
)

no_matching_incidents = int(
    (overlap_df["matching_events"] == 0).sum()
)


# ============================================================
# 9. DAILY FEATURE ENGINEERING
# ============================================================

features_df = df.copy()

features_df["date_only"] = features_df["date"].dt.date
features_df["hour"] = features_df["date"].dt.hour

# After-hours activity:
# Before 8 AM or from 6 PM onwards

features_df["is_after_hours"] = (
    (features_df["hour"] < 8)
    | (features_df["hour"] >= 18)
).astype(int)

# Weekend indicator:
# Saturday = 1, Sunday = 1

features_df["is_weekend"] = (
    features_df["date"].dt.day_of_week >= 5
).astype(int)


# Group activities by user and date

daily_features = features_df.groupby(
    ["user", "date_only"]
).agg(
    total_file_events=("id", "count"),
    unique_files=("filename", "nunique"),
    unique_computers=("pc", "nunique"),
    after_hours_events=("is_after_hours", "sum"),
    is_weekend=("is_weekend", "max")
).reset_index()


# ============================================================
# 10. FILE SIGNATURE EXTRACTION
# ============================================================

features_df["file_signature"] = (
    features_df["content"]
    .fillna("")
    .astype(str)
    .str.strip()
    .str.split()
    .str[0]
)


# ============================================================
# 11. FILE TYPE CLASSIFICATION
# ============================================================

signature = features_df["file_signature"]

features_df["file_type"] = "unknown"

# Legacy Office document signature

features_df.loc[
    signature.str.startswith(
        "D0-CF-11-E0-A1-B1-1A-E1",
        na=False
    ),
    "file_type"
] = "office_document"

# PDF signature

features_df.loc[
    signature.str.startswith("25-50-44-46-2D", na=False),
    "file_type"
] = "pdf"

# ZIP-based formats

features_df.loc[
    signature.str.startswith("50-4B-03-04", na=False),
    "file_type"
] = "zip_archive"

# JPEG signature

features_df.loc[
    signature.str.startswith("FF-D8", na=False),
    "file_type"
] = "jpeg_image"

# Executable signature

features_df.loc[
    signature.str.startswith("4D-5A-90-00", na=False),
    "file_type"
] = "executable"


# ============================================================
# 12. DAILY FILE CATEGORY FEATURES
# ============================================================

file_type_order = [
    "office_document",
    "pdf",
    "zip_archive",
    "jpeg_image",
    "executable",
    "unknown"
]

daily_file_types = features_df.pivot_table(
    index=["user", "date_only"],
    columns="file_type",
    values="id",
    aggfunc="count",
    fill_value=0
).reindex(
    columns=file_type_order,
    fill_value=0
).reset_index()

daily_file_types.columns.name = None

daily_file_types = daily_file_types.rename(columns={
    "office_document": "office_document_events",
    "pdf": "pdf_events",
    "zip_archive": "zip_archive_events",
    "jpeg_image": "jpeg_image_events",
    "executable": "executable_events",
    "unknown": "unknown_format_events"
})


# Merge daily activity and file category features

daily_features_enhanced = daily_features.merge(
    daily_file_types,
    on=["user", "date_only"],
    how="left"
)


# ============================================================
# 13. CLEAN FILE CATEGORY COUNTS
# ============================================================

category_columns = [
    "office_document_events",
    "pdf_events",
    "zip_archive_events",
    "jpeg_image_events",
    "executable_events",
    "unknown_format_events"
]

daily_features_enhanced[category_columns] = (
    daily_features_enhanced[category_columns]
    .fillna(0)
    .astype(int)
)


# ============================================================
# 14. NORMALIZED BEHAVIOURAL FEATURES
# ============================================================

daily_features_enhanced["after_hours_ratio"] = (
    daily_features_enhanced["after_hours_events"]
    / daily_features_enhanced["total_file_events"]
)

file_categories = [
    "executable_events",
    "jpeg_image_events",
    "office_document_events",
    "pdf_events",
    "unknown_format_events",
    "zip_archive_events"
]

for category in file_categories:

    ratio_name = category.replace("_events", "_ratio")

    daily_features_enhanced[ratio_name] = (
        daily_features_enhanced[category]
        / daily_features_enhanced["total_file_events"]
    )


# ============================================================
# 15. FEATURE VALIDATION
# ============================================================

# Check whether file category counts equal total events

category_totals = (
    daily_features_enhanced[category_columns].sum(axis=1)
)

category_validation = (
    category_totals
    == daily_features_enhanced["total_file_events"]
).all()

# Check normalized category ratios

ratio_columns = [
    "executable_ratio",
    "jpeg_image_ratio",
    "office_document_ratio",
    "pdf_ratio",
    "unknown_format_ratio",
    "zip_archive_ratio"
]

ratio_total = (
    daily_features_enhanced[ratio_columns].sum(axis=1)
)

ratio_validation = (
    (ratio_total - 1).abs() < 0.0001
).all()

# Check missing values

missing_values = int(
    daily_features_enhanced.isnull().sum().sum()
)

# Check duplicate user-days

duplicate_user_days = int(
    daily_features_enhanced.duplicated(
        subset=["user", "date_only"]
    ).sum()
)

# Check feature count and user coverage

total_features = len(daily_features_enhanced.columns)

feature_users = daily_features_enhanced["user"].nunique()

# Check redundant features

unique_files_redundant = (
    daily_features_enhanced["total_file_events"]
    == daily_features_enhanced["unique_files"]
).all()

# Check normalized feature missing values

normalized_missing = int(
    daily_features_enhanced[
        ["after_hours_ratio"] + ratio_columns
    ].isnull().sum().sum()
)


# ============================================================
# 16. EXPORT PROCESSED DATASETS
# ============================================================

daily_features.to_csv(
    BASIC_OUTPUT,
    index=False
)

daily_features_enhanced.to_csv(
    ENHANCED_OUTPUT,
    index=False
)


# ============================================================
# 17. FINAL EXECUTION REPORT
# ============================================================

def print_line():
    print("=" * 58)


def report_section(number, title):
    print(f"\n[{number}] {title}")
    print("-" * 58)


print("\n")
print_line()
print("             TRUSTTRACE ML ENGINE")
print("              EXECUTION REPORT")
print_line()

# Dataset overview

report_section("01", "DATASET OVERVIEW")

print(f"Activity records       : {total_records:,}")
print(f"Unique users           : {unique_users:,}")
print(f"Unique computers       : {unique_computers:,}")
print(f"Daily user records     : {total_user_days:,}")
print(f"Date range             : {date_start.date()} to {date_end.date()}")
print(f"Chronological order    : {'YES' if records_sorted else 'NO'}")

# Incident validation

report_section("02", "INCIDENT VALIDATION")

print(f"Total incident labels  : {len(labels):,}")
print(f"Valid incident labels  : {len(valid_labels):,}")
print(f"Invalid incident labels: {len(invalid_labels):,}")
print(f"r4.2 incidents         : {len(r42_labels):,}")
print(f"Matching incidents     : {matching_incidents:,}")
print(f"No matching activity   : {no_matching_incidents:,}")

# Feature engineering

report_section("03", "FEATURE ENGINEERING")

print(f"Daily records          : {len(daily_features_enhanced):,}")
print(f"Total columns          : {total_features}")
print(f"Unique users           : {feature_users:,}")
print(f"Normalized features   : {len(ratio_columns) + 1}")

# Validation

report_section("04", "DATA QUALITY VALIDATION")

print(
    f"File category totals   : {'PASSED' if category_validation else 'FAILED'}"
)

print(
    f"Category ratio totals  : {'PASSED' if ratio_validation else 'FAILED'}"
)

print(f"Missing values         : {missing_values:,}")
print(f"Duplicate user-days    : {duplicate_user_days:,}")
print(f"Normalized missing     : {normalized_missing:,}")

print(
    f"Unique files redundant : {'YES' if unique_files_redundant else 'NO'}"
)

# Behavioural statistics

report_section("05", "BEHAVIOURAL SUMMARY")

print(f"After-hours activities : {after_hours_count:,}")
print(f"After-hours percentage : {after_hours_percentage:.2f}%")
print(f"Average daily activity : {daily_activity_mean:.2f}")
print(f"Unusual user-days      : {unusual_days_count:,}")

# Exported files

report_section("06", "EXPORTED FILES")

print(f"Basic features         : {BASIC_OUTPUT}")
print(f"Enhanced features      : {ENHANCED_OUTPUT}")
print(f"Hourly activity graph  : {HOURLY_GRAPH}")
print(f"Daily activity graph   : {DAILY_GRAPH}")

# Final status

all_validations_passed = (
    category_validation
    and ratio_validation
    and missing_values == 0
    and duplicate_user_days == 0
    and normalized_missing == 0
)

print("\n")
print_line()

if all_validations_passed:
    print("       ALL VALIDATIONS PASSED")
    print("       TRUSTTRACE PIPELINE COMPLETED")
else:
    print("       VALIDATION ISSUES DETECTED")
    print("       PLEASE REVIEW THE REPORT")

print_line()
print("\n")
