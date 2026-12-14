from datetime import datetime, timedelta, timezone
from fastapi.testclient import TestClient

from src.api.app import app
from src.inference.forecaster import forecast_machine_health

client = TestClient(app)


def _make_series(scores, step_seconds=60, start=None):
    base = start or datetime(2026, 12, 13, 12, 0, 0, tzinfo=timezone.utc)
    return [
        {
            "timestamp": (base + timedelta(seconds=i * step_seconds)).isoformat(),
            "health_score": s,
        }
        for i, s in enumerate(scores)
    ]


def test_increasing_health_trend():
    obs = _make_series([70.0, 72.0, 74.0, 76.0, 78.0, 80.0], step_seconds=120)
    res = forecast_machine_health("M001", obs, horizon_minutes=15, steps=5)

    assert res["available"] is True
    assert res["status"] == "AVAILABLE"
    assert res["trend"] == "IMPROVING"
    assert res["estimated_health_change"] > 1.5
    assert 80.0 < res["predicted_health_score"] <= 100.0
    assert len(res["forecast_points"]) == 5


def test_decreasing_health_trend():
    obs = _make_series([90.0, 86.0, 82.0, 78.0, 74.0, 70.0], step_seconds=120)
    res = forecast_machine_health("M001", obs, horizon_minutes=15, steps=5)

    assert res["available"] is True
    assert res["trend"] == "DECLINING"
    assert res["estimated_health_change"] < -1.5
    assert 0.0 <= res["predicted_health_score"] < 70.0


def test_stable_health_trend():
    obs = _make_series([85.0, 85.2, 84.9, 85.1, 85.0, 85.1], step_seconds=120)
    res = forecast_machine_health("M001", obs, horizon_minutes=15, steps=5)

    assert res["available"] is True
    assert res["trend"] == "STABLE"
    assert abs(res["estimated_health_change"]) <= 1.5


def test_insufficient_samples():
    obs = _make_series([80.0, 81.0, 82.0, 83.0], step_seconds=120)
    res = forecast_machine_health("M001", obs)

    assert res["available"] is False
    assert res["status"] == "INSUFFICIENT_DATA"
    assert res["forecast_points"] == []


def test_insufficient_time_coverage():
    obs = _make_series([80.0, 81.0, 82.0, 83.0, 84.0], step_seconds=5)
    res = forecast_machine_health("M001", obs)

    assert res["available"] is False
    assert res["status"] == "INSUFFICIENT_COVERAGE"


def test_invalid_observations_and_duplicates_and_irregular_intervals():
    base = datetime(2026, 12, 13, 12, 0, 0, tzinfo=timezone.utc)
    obs = [
        {"timestamp": (base + timedelta(seconds=300)).isoformat(), "health_score": 80.0},
        {"timestamp": (base + timedelta(seconds=0)).isoformat(), "health_score": 85.0},
        {"timestamp": (base + timedelta(seconds=0)).isoformat(), "health_score": 87.0},  # duplicate -> avg 86.0
        {"timestamp": (base + timedelta(seconds=90)).isoformat(), "health_score": 84.0},
        {"timestamp": (base + timedelta(seconds=150)).isoformat(), "health_score": 83.0},
        {"timestamp": (base + timedelta(seconds=210)).isoformat(), "health_score": 82.0},
        {"timestamp": (base + timedelta(seconds=240)).isoformat(), "health_score": -5.0},  # invalid
        {"timestamp": (base + timedelta(seconds=260)).isoformat(), "health_score": 120.0},  # invalid
        {"timestamp": "not-a-timestamp", "health_score": 80.0},  # invalid
        {"timestamp": (base + timedelta(seconds=280)).isoformat(), "health_score": None},  # invalid
    ]
    res = forecast_machine_health("M001", obs, horizon_minutes=15, steps=5)

    assert res["available"] is True
    assert res["sample_count"] == 5
    assert res["invalid_sample_count"] == 4
    assert res["historical_points"][0]["health_score"] == 86.0
    assert res["historical_points"][-1]["health_score"] == 80.0


def test_clamping_within_zero_to_hundred():
    obs_low = _make_series([30.0, 22.0, 14.0, 6.0, 2.0], step_seconds=60)
    res_low = forecast_machine_health("M001", obs_low, horizon_minutes=15, steps=5)
    assert all(0.0 <= pt["health_score"] <= 100.0 for pt in res_low["forecast_points"])

    obs_high = _make_series([80.0, 85.0, 90.0, 95.0, 99.0], step_seconds=60)
    res_high = forecast_machine_health("M001", obs_high, horizon_minutes=15, steps=5)
    assert all(0.0 <= pt["health_score"] <= 100.0 for pt in res_high["forecast_points"])


def test_chronological_holdout_mae_computed():
    obs = _make_series([90, 89, 88, 87, 86, 85, 84, 83, 82, 81, 80, 79], step_seconds=60)
    res = forecast_machine_health("M001", obs, horizon_minutes=15, steps=5)

    assert res["available"] is True
    assert res["holdout_mae"] is not None
    assert res["holdout_mae"] >= 0.0


def test_fastapi_forecast_endpoint():
    obs = _make_series([85.0, 84.5, 84.0, 83.5, 83.0, 82.5], step_seconds=60)
    resp = client.post(
        "/forecast",
        json={
            "machine_code": "M001",
            "observations": obs,
            "horizon_minutes": 15,
            "steps": 5,
        },
    )
    assert resp.status_code == 200
    data = resp.json()
    assert data["machine_code"] == "M001"
    assert data["available"] is True
    assert len(data["forecast_points"]) == 5
