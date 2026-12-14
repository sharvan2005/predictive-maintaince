package com.pmp.predictivemaintenance.prediction.client.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record MlForecastResponse(
        @JsonProperty("machine_code") String machineCode,
        boolean available,
        String status,
        String reason,
        @JsonProperty("model_name") String modelName,
        @JsonProperty("horizon_minutes") Integer horizonMinutes,
        @JsonProperty("latest_health_score") Double latestHealthScore,
        @JsonProperty("latest_observation_timestamp") String latestObservationTimestamp,
        @JsonProperty("predicted_health_score") Double predictedHealthScore,
        @JsonProperty("estimated_health_change") Double estimatedHealthChange,
        String trend,
        @JsonProperty("stable_threshold") Double stableThreshold,
        @JsonProperty("slope_per_minute") Double slopePerMinute,
        @JsonProperty("holdout_mae") Double holdoutMae,
        @JsonProperty("sample_count") Integer sampleCount,
        @JsonProperty("invalid_sample_count") Integer invalidSampleCount,
        @JsonProperty("historical_start_timestamp") String historicalStartTimestamp,
        @JsonProperty("historical_end_timestamp") String historicalEndTimestamp,
        @JsonProperty("generated_at") String generatedAt,
        @JsonProperty("historical_points") List<HealthPoint> historicalPoints,
        @JsonProperty("forecast_points") List<HealthPoint> forecastPoints
) {
    public record HealthPoint(
            String timestamp,
            @JsonProperty("health_score") Double healthScore
    ) {}
}
