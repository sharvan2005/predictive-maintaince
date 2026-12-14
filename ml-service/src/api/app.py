from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
from typing import Dict, List, Optional

from src.inference.predictor import PredictiveMaintenanceModel
from src.inference.forecaster import forecast_machine_health
from fastapi.middleware.cors import CORSMiddleware


app = FastAPI(title="Predictive Maintenance Inference API")


# ---------------------------------------------------------
# CORS
# ---------------------------------------------------------

app.add_middleware(
    CORSMiddleware,
    allow_origins=[
        "http://localhost:5173",
        "http://localhost:3000",
    ],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


# ---------------------------------------------------------
# ML Model
# ---------------------------------------------------------

# Initialize model lazily so that tests can run even if
# the trained model is not available.
model_instance = None


def get_model():
    global model_instance

    if model_instance is None:
        try:
            model_instance = PredictiveMaintenanceModel()
        except FileNotFoundError as e:
            # Do not crash the server during startup.
            # Endpoints will return an appropriate error.
            print(f"Warning: {e}")

    return model_instance


# ---------------------------------------------------------
# Prediction Request / Response Models
# ---------------------------------------------------------

class PredictRequest(BaseModel):
    machine_id: str | None = None
    features: Dict[str, float]

    model_config = {"extra": "forbid"}


class ExplanationModel(BaseModel):
    feature_name: str
    shap_value: float
    absolute_shap_value: float
    direction: str


class PredictResponse(BaseModel):
    failure_probability: float
    confidence: float
    prediction: str
    model_version: str
    health_score: float
    risk_level: str
    baseline_deviations: Dict[str, float]
    explanations: List[ExplanationModel]

    model_config = {"extra": "forbid"}


# ---------------------------------------------------------
# Health Check
# ---------------------------------------------------------

@app.get("/health")
def health_check():
    m = get_model()

    if m is None:
        return {
            "status": "degraded",
            "message": "Model not loaded"
        }

    return {
        "status": "ok",
        "model_version": m.version
    }


# ---------------------------------------------------------
# Raw Telemetry Models
# ---------------------------------------------------------

class RawTelemetry(BaseModel):
    timestamp: str
    vibration: float
    temperature: float
    current: float
    water_flow: float


class ExtractFeaturesRequest(BaseModel):
    machine_id: str | None = None
    telemetry_window: List[RawTelemetry]


class ExtractFeaturesResponse(BaseModel):
    features: Dict[str, float]


# ---------------------------------------------------------
# Feature Extraction API
# ---------------------------------------------------------

@app.post(
    "/features/extract",
    response_model=ExtractFeaturesResponse
)
def extract_features_api(request: ExtractFeaturesRequest):

    import pandas as pd
    from src.pipeline.feature_pipeline import process_telemetry

    # Convert telemetry window to DataFrame
    df = pd.DataFrame(
        [t.model_dump() for t in request.telemetry_window]
    )

    df["timestamp"] = pd.to_datetime(df["timestamp"], format="ISO8601")

    try:
        # Extract features
        features_df = process_telemetry(df)

        if features_df.empty:
            raise ValueError(
                "Could not extract features from the provided window."
            )

        # Get first feature vector
        feature_dict = features_df.iloc[0].to_dict()

        # Remove metadata fields if present
        for key in ["window_id", "machine_id", "label"]:
            feature_dict.pop(key, None)

        return ExtractFeaturesResponse(
            features=feature_dict
        )

    except Exception as e:
        raise HTTPException(
            status_code=400,
            detail=f"Feature extraction failed: {str(e)}"
        )


# ---------------------------------------------------------
# Prediction API
# ---------------------------------------------------------

@app.post(
    "/predict",
    response_model=PredictResponse
)
def predict(request: PredictRequest):

    m = get_model()

    if m is None:
        raise HTTPException(
            status_code=503,
            detail="Model is not available. Please run training first."
        )

    try:
        result = m.predict(
            request.features,
            machine_id=request.machine_id
        )

        return PredictResponse(**result)

    except ValueError as e:
        # Example: missing required features
        raise HTTPException(
            status_code=400,
            detail=str(e)
        )

    except Exception as e:
        print(f"Prediction error: {e}")

        raise HTTPException(
            status_code=500,
            detail="Internal inference error"
        )


# ---------------------------------------------------------
# Future Health Forecasting API
# ---------------------------------------------------------


class HealthObservationInput(BaseModel):
    timestamp: str
    health_score: Optional[float] = None


class ForecastRequest(BaseModel):
    machine_code: str
    observations: List[HealthObservationInput]
    horizon_minutes: int = 15
    steps: int = 5


class HealthPointOutput(BaseModel):
    timestamp: str
    health_score: float


class ForecastResponse(BaseModel):
    machine_code: str
    available: bool
    status: str
    reason: Optional[str] = None
    model_name: str
    horizon_minutes: int
    latest_health_score: Optional[float] = None
    latest_observation_timestamp: Optional[str] = None
    predicted_health_score: Optional[float] = None
    estimated_health_change: Optional[float] = None
    trend: Optional[str] = None
    stable_threshold: Optional[float] = None
    slope_per_minute: Optional[float] = None
    holdout_mae: Optional[float] = None
    sample_count: int
    invalid_sample_count: int = 0
    historical_start_timestamp: Optional[str] = None
    historical_end_timestamp: Optional[str] = None
    generated_at: str
    historical_points: List[HealthPointOutput] = []
    forecast_points: List[HealthPointOutput] = []


@app.post(
    "/forecast",
    response_model=ForecastResponse,
)
def forecast_health(request: ForecastRequest):
    if request.horizon_minutes <= 0 or request.horizon_minutes > 120:
        raise HTTPException(
            status_code=400,
            detail="horizon_minutes must be between 1 and 120.",
        )
    if request.steps <= 0 or request.steps > 30:
        raise HTTPException(
            status_code=400,
            detail="steps must be between 1 and 30.",
        )

    try:
        result = forecast_machine_health(
            machine_code=request.machine_code,
            observations=[obs.model_dump() for obs in request.observations],
            horizon_minutes=request.horizon_minutes,
            steps=request.steps,
        )
        return ForecastResponse(**result)
    except Exception as e:
        print(f"Forecast error: {e}")
        raise HTTPException(
            status_code=500,
            detail="Internal forecasting error",
        )
