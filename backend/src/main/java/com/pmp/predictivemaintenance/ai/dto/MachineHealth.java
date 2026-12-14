package com.pmp.predictivemaintenance.ai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/**
 * Data transfer object representing the current health and predictive maintenance status of a machine.
 * Returned by {@link com.pmp.predictivemaintenance.ai.tools.MachineHealthTool} and exposed to Gemini.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MachineHealth(
        String machineCode,
        Double healthScore,
        Double failureProbability,
        Double confidence,
        String faultType,
        String modelVersion,
        Instant timestamp,
        String status,
        String riskLevel,
        SensorSummary sensorData,
        String message
) {
    public record SensorSummary(
            Double vibration,
            Double temperature,
            Double current,
            Double waterFlow,
            Instant timestamp
    ) {}

    /**
     * Backward-compatible 7-argument constructor.
     */
    public MachineHealth(
            String machineCode,
            Double healthScore,
            Double failureProbability,
            Double confidence,
            String faultType,
            String modelVersion,
            Instant timestamp
    ) {
        this(machineCode, healthScore, failureProbability, confidence, faultType, modelVersion, timestamp, null, null, null, null);
    }

    public static MachineHealth notFound(String machineCode) {
        return new MachineHealth(
                machineCode, null, null, null, null, null, null,
                "NOT_FOUND", "UNKNOWN", null,
                "Machine with code '" + machineCode + "' does not exist in the database."
        );
    }

    public static MachineHealth noPredictions(String machineCode, String status, SensorSummary sensorSummary) {
        return new MachineHealth(
                machineCode, null, null, null, null, null, null,
                status, "UNKNOWN", sensorSummary,
                "Machine exists with status '" + status + "', but no predictive maintenance model predictions have been recorded yet."
        );
    }

    public static MachineHealth error(String machineCode, String errorDetail) {
        return new MachineHealth(
                machineCode, null, null, null, null, null, null,
                "ERROR", "UNKNOWN", null,
                "Failed to retrieve machine health due to service error: " + errorDetail
        );
    }
}
