package com.pmp.predictivemaintenance.ai.tools;

import com.pmp.predictivemaintenance.ai.dto.MachineHealth;
import com.pmp.predictivemaintenance.machine.Machine;
import com.pmp.predictivemaintenance.machine.repository.MachineRepository;
import com.pmp.predictivemaintenance.prediction.Prediction;
import com.pmp.predictivemaintenance.prediction.repository.PredictionRepository;
import com.pmp.predictivemaintenance.telemetry.Telemetry;
import com.pmp.predictivemaintenance.telemetry.repository.TelemetryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Spring AI Tool allowing Gemini to look up real-time health metrics,
 * latest predictive maintenance inferences, and sensor telemetry for industrial machines.
 */
@Component
public class MachineHealthTool {

    private static final Logger log = LoggerFactory.getLogger(MachineHealthTool.class);

    private final MachineRepository machineRepository;
    private final PredictionRepository predictionRepository;
    private final TelemetryRepository telemetryRepository;

    public MachineHealthTool(
            MachineRepository machineRepository,
            PredictionRepository predictionRepository,
            TelemetryRepository telemetryRepository) {
        this.machineRepository = machineRepository;
        this.predictionRepository = predictionRepository;
        this.telemetryRepository = telemetryRepository;
    }

    /**
     * Retrieves structured health, prediction, and telemetry data for a machine code.
     *
     * @param machineCode the unique machine code (e.g. 'M001')
     * @return the structured {@link MachineHealth} record
     */
    @Tool(description = "Retrieve current health score, failure probability, fault type, risk level, and sensor telemetry for an industrial machine using its machine code (e.g., 'M001')")
    public MachineHealth getMachineHealth(
            @ToolParam(description = "The unique machine code to look up (for example: 'M001')") String machineCode) {

        log.info("Tool invoked: getMachineHealth with machineCode='{}'", machineCode);

        if (machineCode == null || machineCode.isBlank()) {
            log.warn("MachineHealthTool called with null or empty machineCode");
            return MachineHealth.notFound("");
        }

        String normalizedCode = machineCode.trim();

        try {
            // Find machine with fallback to uppercase or hyphen removal (e.g. M-001 -> M001)
            Optional<Machine> machineOpt = machineRepository.findByMachineCode(normalizedCode);
            if (machineOpt.isEmpty()) {
                machineOpt = machineRepository.findByMachineCode(normalizedCode.toUpperCase());
            }
            if (machineOpt.isEmpty() && normalizedCode.contains("-")) {
                machineOpt = machineRepository.findByMachineCode(normalizedCode.replace("-", "").toUpperCase());
            }

            if (machineOpt.isEmpty()) {
                log.warn("MachineHealthTool: Machine '{}' not found in database", normalizedCode);
                return MachineHealth.notFound(normalizedCode);
            }

            Machine machine = machineOpt.get();
            String exactCode = machine.getMachineCode();

            // Query authoritative prediction data
            List<Prediction> latestPredictions = predictionRepository.findTop1ByMachineIdOrderByTsDesc(machine.getId());
            Optional<Telemetry> latestTelemetryOpt = telemetryRepository.findFirstByMachineIdOrderByTsDesc(machine.getId());

            MachineHealth.SensorSummary sensorSummary = latestTelemetryOpt
                    .map(t -> new MachineHealth.SensorSummary(
                            t.getVibration(),
                            t.getTemperature(),
                            t.getCurrent(),
                            t.getWaterFlow(),
                            t.getTs()
                    ))
                    .orElse(null);

            if (latestPredictions.isEmpty()) {
                log.info("MachineHealthTool: Machine '{}' found with status '{}', but has no stored predictions",
                        exactCode, machine.getStatus());
                return MachineHealth.noPredictions(exactCode, machine.getStatus().name(), sensorSummary);
            }

            Prediction latest = latestPredictions.get(0);
            String riskLevel = calculateRiskLevel(latest.getHealthScore());

            log.info("MachineHealthTool: Successfully retrieved prediction for '{}' - healthScore={}, faultType={}, failureProbability={}, riskLevel={}",
                    exactCode, latest.getHealthScore(), latest.getFaultType(), latest.getFailureProbability(), riskLevel);

            return new MachineHealth(
                    exactCode,
                    latest.getHealthScore(),
                    latest.getFailureProbability(),
                    latest.getConfidence(),
                    latest.getFaultType(),
                    latest.getModelVersion(),
                    latest.getTs(),
                    machine.getStatus().name(),
                    riskLevel,
                    sensorSummary,
                    "Authoritative prediction and health metrics retrieved successfully."
            );

        } catch (Exception ex) {
            log.error("MachineHealthTool: Error querying database for machine '{}': {}", normalizedCode, ex.getMessage(), ex);
            return MachineHealth.error(normalizedCode, ex.getMessage());
        }
    }

    private String calculateRiskLevel(Double healthScore) {
        if (healthScore == null) return "UNKNOWN";
        if (healthScore < 20.0) return "CRITICAL";
        if (healthScore < 40.0) return "HIGH";
        if (healthScore < 60.0) return "MEDIUM";
        if (healthScore < 80.0) return "LOW";
        return "HEALTHY";
    }
}
