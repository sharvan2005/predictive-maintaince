package com.pmp.predictivemaintenance.prediction.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MachineForecastResponse(
        String machineCode,
        boolean available,
        String status,
        String reason,
        boolean stale,
        Double latestHealthScore,
        Instant latestObservationTimestamp,
        List<HealthScorePoint> historicalPoints,
        List<HealthScorePoint> forecastPoints,
        Integer horizonMinutes,
        Double predictedHealthScore,
        Double estimatedHealthChange,
        String trend,
        String modelName,
        Integer sampleCount,
        Double holdoutMae,
        Instant historicalStartTimestamp,
        Instant historicalEndTimestamp,
        Instant generatedAt
) {
    public record HealthScorePoint(
            Instant timestamp,
            Double healthScore
    ) {}

    public static MachineForecastResponse unavailable(
            String machineCode,
            String status,
            String reason,
            boolean stale,
            Double latestHealthScore,
            Instant latestObservationTimestamp,
            List<HealthScorePoint> historicalPoints,
            Integer sampleCount,
            Instant historicalStartTimestamp,
            Instant historicalEndTimestamp
    ) {
        return new MachineForecastResponse(
                machineCode,
                false,
                status,
                reason,
                stale,
                latestHealthScore,
                latestObservationTimestamp,
                historicalPoints,
                List.of(),
                15,
                null,
                null,
                null,
                "Time-Based Linear Regression Baseline (scikit-learn)",
                sampleCount,
                null,
                historicalStartTimestamp,
                historicalEndTimestamp,
                Instant.now()
        );
    }
}
