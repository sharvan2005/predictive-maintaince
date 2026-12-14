from __future__ import annotations

from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
from typing import List, Optional
import math

import numpy as np
from sklearn.linear_model import LinearRegression

MODEL_NAME = "Time-Based Linear Regression Baseline (scikit-learn)"
MIN_SAMPLES = 5
MIN_COVERAGE_SECONDS = 60.0
DEFAULT_HORIZON_MINUTES = 15
DEFAULT_FORECAST_STEPS = 5
STABLE_CHANGE_THRESHOLD = 1.5


@dataclass
class HealthPoint:
    timestamp: datetime
    health_score: float


def _parse_iso_timestamp(ts_str: str) -> Optional[datetime]:
    try:
        normalized = ts_str.strip()
        if normalized.endswith("Z"):
            normalized = normalized[:-1] + "+00:00"
        dt = datetime.fromisoformat(normalized)
        if dt.tzinfo is None:
            dt = dt.replace(tzinfo=timezone.utc)
        return dt.astimezone(timezone.utc)
    except Exception:
        return None


def _clean_and_sort_observations(raw_observations: List[dict]) -> tuple[List[HealthPoint], int]:
    """
    Validates health scores in [0, 100], parses ISO-8601 timestamps,
    sorts chronologically, and deduplicates identical timestamps by averaging.
    Returns (cleaned_points, invalid_count).
    """
    valid_raw: List[HealthPoint] = []
    invalid_count = 0

    for item in raw_observations:
        ts_val = item.get("timestamp")
        score_val = item.get("health_score")

        if not isinstance(ts_val, str) or score_val is None:
            invalid_count += 1
            continue

        dt = _parse_iso_timestamp(ts_val)
        try:
            score = float(score_val)
        except (TypeError, ValueError):
            invalid_count += 1
            continue

        if dt is None or not math.isfinite(score) or score < 0.0 or score > 100.0:
            invalid_count += 1
            continue

        valid_raw.append(HealthPoint(timestamp=dt, health_score=score))

    valid_raw.sort(key=lambda p: p.timestamp)

    # Deduplicate identical timestamps by averaging their valid health scores
    deduped: List[HealthPoint] = []
    i = 0
    while i < len(valid_raw):
        current_ts = valid_raw[i].timestamp
        scores = [valid_raw[i].health_score]
        j = i + 1
        while j < len(valid_raw) and valid_raw[j].timestamp == current_ts:
            scores.append(valid_raw[j].health_score)
            j += 1
        avg_score = round(sum(scores) / len(scores), 2)
        deduped.append(HealthPoint(timestamp=current_ts, health_score=avg_score))
        i = j

    return deduped, invalid_count


def _clamp_score(value: float) -> float:
    return round(max(0.0, min(100.0, float(value))), 2)


def _classify_trend(estimated_change: float) -> str:
    if estimated_change > STABLE_CHANGE_THRESHOLD:
        return "IMPROVING"
    if estimated_change < -STABLE_CHANGE_THRESHOLD:
        return "DECLINING"
    return "STABLE"


def forecast_machine_health(
    machine_code: str,
    observations: List[dict],
    horizon_minutes: int = DEFAULT_HORIZON_MINUTES,
    steps: int = DEFAULT_FORECAST_STEPS,
) -> dict:
    """
    Generates a baseline future machine-health trend forecast using time-based
    Linear Regression over actual chronological timestamps.
    """
    now_utc = datetime.now(timezone.utc)
    cleaned, invalid_count = _clean_and_sort_observations(observations)

    if len(cleaned) < MIN_SAMPLES:
        return {
            "machine_code": machine_code,
            "available": False,
            "status": "INSUFFICIENT_DATA",
            "reason": (
                f"At least {MIN_SAMPLES} valid historical health observations are required "
                f"for forecasting (found {len(cleaned)} valid, {invalid_count} invalid)."
            ),
            "model_name": MODEL_NAME,
            "horizon_minutes": horizon_minutes,
            "sample_count": len(cleaned),
            "invalid_sample_count": invalid_count,
            "generated_at": now_utc.isoformat(),
            "historical_points": [
                {"timestamp": p.timestamp.isoformat(), "health_score": p.health_score}
                for p in cleaned
            ],
            "forecast_points": [],
        }

    earliest_ts = cleaned[0].timestamp
    latest_ts = cleaned[-1].timestamp
    coverage_seconds = (latest_ts - earliest_ts).total_seconds()

    if coverage_seconds < MIN_COVERAGE_SECONDS:
        return {
            "machine_code": machine_code,
            "available": False,
            "status": "INSUFFICIENT_COVERAGE",
            "reason": (
                f"Historical observations span {coverage_seconds:.1f}s, which is below the "
                f"minimum {MIN_COVERAGE_SECONDS:.0f}s coverage required for trend forecasting."
            ),
            "model_name": MODEL_NAME,
            "horizon_minutes": horizon_minutes,
            "latest_health_score": cleaned[-1].health_score,
            "latest_observation_timestamp": latest_ts.isoformat(),
            "historical_start_timestamp": earliest_ts.isoformat(),
            "historical_end_timestamp": latest_ts.isoformat(),
            "sample_count": len(cleaned),
            "invalid_sample_count": invalid_count,
            "generated_at": now_utc.isoformat(),
            "historical_points": [
                {"timestamp": p.timestamp.isoformat(), "health_score": p.health_score}
                for p in cleaned
            ],
            "forecast_points": [],
        }

    # Elapsed time in minutes from earliest observation
    x_minutes = np.array(
        [(p.timestamp - earliest_ts).total_seconds() / 60.0 for p in cleaned],
        dtype=float,
    ).reshape(-1, 1)
    y_scores = np.array([p.health_score for p in cleaned], dtype=float)

    # Chronological holdout evaluation when sufficient samples exist
    holdout_mae: Optional[float] = None
    if len(cleaned) >= 10:
        holdout_size = max(2, int(len(cleaned) * 0.2))
        split_idx = len(cleaned) - holdout_size
        eval_model = LinearRegression()
        eval_model.fit(x_minutes[:split_idx], y_scores[:split_idx])
        eval_preds = np.clip(eval_model.predict(x_minutes[split_idx:]), 0.0, 100.0)
        holdout_mae = round(float(np.mean(np.abs(y_scores[split_idx:] - eval_preds))), 2)

    # Fit final baseline model on all valid observations in the window
    model = LinearRegression()
    model.fit(x_minutes, y_scores)

    latest_x = (latest_ts - earliest_ts).total_seconds() / 60.0
    step_minutes = horizon_minutes / float(max(1, steps))

    forecast_points = []
    for step_idx in range(1, max(1, steps) + 1):
        offset_min = step_idx * step_minutes
        target_ts = latest_ts + timedelta(minutes=offset_min)
        target_x = np.array([[latest_x + offset_min]], dtype=float)
        predicted = _clamp_score(model.predict(target_x)[0])
        forecast_points.append(
            {
                "timestamp": target_ts.isoformat(),
                "health_score": predicted,
            }
        )

    latest_observed_score = cleaned[-1].health_score
    predicted_end_score = forecast_points[-1]["health_score"]
    estimated_change = round(predicted_end_score - latest_observed_score, 2)
    trend = _classify_trend(estimated_change)

    return {
        "machine_code": machine_code,
        "available": True,
        "status": "AVAILABLE",
        "reason": None,
        "model_name": MODEL_NAME,
        "horizon_minutes": horizon_minutes,
        "latest_health_score": latest_observed_score,
        "latest_observation_timestamp": latest_ts.isoformat(),
        "predicted_health_score": predicted_end_score,
        "estimated_health_change": estimated_change,
        "trend": trend,
        "stable_threshold": STABLE_CHANGE_THRESHOLD,
        "slope_per_minute": round(float(model.coef_[0]), 4),
        "holdout_mae": holdout_mae,
        "sample_count": len(cleaned),
        "invalid_sample_count": invalid_count,
        "historical_start_timestamp": earliest_ts.isoformat(),
        "historical_end_timestamp": latest_ts.isoformat(),
        "generated_at": now_utc.isoformat(),
        "historical_points": [
            {"timestamp": p.timestamp.isoformat(), "health_score": p.health_score}
            for p in cleaned
        ],
        "forecast_points": forecast_points,
    }
