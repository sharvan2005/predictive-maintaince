package com.pmp.predictivemaintenance.prediction.client.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record MlForecastRequest(
        @JsonProperty("machine_code") String machineCode,
        List<ObservationInput> observations,
        @JsonProperty("horizon_minutes") int horizonMinutes,
        int steps
) {
    public record ObservationInput(
            String timestamp,
            @JsonProperty("health_score") Double healthScore
    ) {}
}
