package com.pmp.predictivemaintenance.ai.tools;

import com.pmp.predictivemaintenance.common.exception.ResourceNotFoundException;
import com.pmp.predictivemaintenance.prediction.dto.MachineForecastResponse;
import com.pmp.predictivemaintenance.prediction.service.HealthForecastService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Spring AI Tool allowing Gemini to retrieve baseline future machine-health
 * trend forecasts generated from historical prediction records.
 */
@Component
public class MachineForecastTool {

    private static final Logger log = LoggerFactory.getLogger(MachineForecastTool.class);

    private final HealthForecastService healthForecastService;

    public MachineForecastTool(HealthForecastService healthForecastService) {
        this.healthForecastService = healthForecastService;
    }

    @Tool(description = """
            Retrieve the future machine-health trend forecast for an industrial machine
            using its machine code (e.g., 'M001').
            Returns latest observed health score, predicted future health score at the
            end of the forecast horizon, estimated health-score change, trend
            (IMPROVING, STABLE, or DECLINING), forecast horizon in minutes,
            forecasting model name, and availability status.
            """)
    public MachineForecastResponse getMachineHealthForecast(
            @ToolParam(description = "The unique machine code to forecast (for example: 'M001')")
            String machineCode) {

        log.info("Tool invoked: getMachineHealthForecast with machineCode='{}'", machineCode);

        if (machineCode == null || machineCode.isBlank()) {
            return MachineForecastResponse.unavailable(
                    "",
                    "INVALID_MACHINE_CODE",
                    "Machine code cannot be empty.",
                    false,
                    null,
                    null,
                    List.of(),
                    0,
                    null,
                    null
            );
        }

        try {
            return healthForecastService.getForecast(machineCode.trim());
        } catch (ResourceNotFoundException ex) {
            return MachineForecastResponse.unavailable(
                    machineCode.trim(),
                    "NOT_FOUND",
                    ex.getMessage(),
                    false,
                    null,
                    null,
                    List.of(),
                    0,
                    null,
                    null
            );
        } catch (ResponseStatusException ex) {
            return MachineForecastResponse.unavailable(
                    machineCode.trim(),
                    "SERVICE_UNAVAILABLE",
                    ex.getReason() != null ? ex.getReason() : "Forecasting service is currently unavailable.",
                    false,
                    null,
                    null,
                    List.of(),
                    0,
                    null,
                    null
            );
        } catch (Exception ex) {
            log.error("MachineForecastTool failed for machine '{}': {}", machineCode, ex.getMessage(), ex);
            return MachineForecastResponse.unavailable(
                    machineCode.trim(),
                    "ERROR",
                    "Failed to retrieve health forecast: " + ex.getMessage(),
                    false,
                    null,
                    null,
                    List.of(),
                    0,
                    null,
                    null
            );
        }
    }
}
