package com.pmp.predictivemaintenance.ai.tools;

import com.pmp.predictivemaintenance.common.exception.ResourceNotFoundException;
import com.pmp.predictivemaintenance.prediction.dto.MachineForecastResponse;
import com.pmp.predictivemaintenance.prediction.service.HealthForecastService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MachineForecastToolTest {

    @Mock
    private HealthForecastService healthForecastService;

    private MachineForecastTool tool;

    @BeforeEach
    void setUp() {
        tool = new MachineForecastTool(healthForecastService);
    }

    @Test
    void shouldReturnForecastWhenAvailable() {
        Instant now = Instant.now();
        MachineForecastResponse expected = new MachineForecastResponse(
                "M001", true, "AVAILABLE", null, false,
                84.0, now, List.of(), List.of(),
                15, 86.5, 2.5, "IMPROVING",
                "Time-Based Linear Regression Baseline (scikit-learn)",
                30, 0.5, now.minusSeconds(600), now, now
        );
        when(healthForecastService.getForecast("M001")).thenReturn(expected);

        MachineForecastResponse result = tool.getMachineHealthForecast("M001");

        assertThat(result.available()).isTrue();
        assertThat(result.trend()).isEqualTo("IMPROVING");
        assertThat(result.predictedHealthScore()).isEqualTo(86.5);
    }

    @Test
    void shouldHandleUnknownMachineGracefully() {
        when(healthForecastService.getForecast("M999"))
                .thenThrow(new ResourceNotFoundException("Machine not found with code: M999"));

        MachineForecastResponse result = tool.getMachineHealthForecast("M999");

        assertThat(result.available()).isFalse();
        assertThat(result.status()).isEqualTo("NOT_FOUND");
        assertThat(result.reason()).contains("M999");
    }

    @Test
    void shouldHandleMlServiceUnavailableGracefully() {
        when(healthForecastService.getForecast("M001"))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "ML service down"));

        MachineForecastResponse result = tool.getMachineHealthForecast("M001");

        assertThat(result.available()).isFalse();
        assertThat(result.status()).isEqualTo("SERVICE_UNAVAILABLE");
        assertThat(result.reason()).contains("ML service down");
    }
}
