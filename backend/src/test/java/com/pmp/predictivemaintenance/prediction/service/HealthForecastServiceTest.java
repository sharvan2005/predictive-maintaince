package com.pmp.predictivemaintenance.prediction.service;

import com.pmp.predictivemaintenance.common.exception.ResourceNotFoundException;
import com.pmp.predictivemaintenance.machine.Machine;
import com.pmp.predictivemaintenance.machine.repository.MachineRepository;
import com.pmp.predictivemaintenance.prediction.Prediction;
import com.pmp.predictivemaintenance.prediction.client.MlPredictionClient;
import com.pmp.predictivemaintenance.prediction.client.dto.MlForecastResponse;
import com.pmp.predictivemaintenance.prediction.dto.MachineForecastResponse;
import com.pmp.predictivemaintenance.prediction.repository.PredictionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Field;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HealthForecastServiceTest {

    @Mock
    private MachineRepository machineRepository;

    @Mock
    private PredictionRepository predictionRepository;

    @Mock
    private MlPredictionClient mlPredictionClient;

    private HealthForecastService service;

    private Machine machine;
    private UUID machineId;

    @BeforeEach
    void setUp() throws Exception {
        service = new HealthForecastService(machineRepository, predictionRepository, mlPredictionClient);
        machineId = UUID.randomUUID();
        machine = new Machine("M001", "Motor 1", "MOTOR", "Bay 1");
        Field idField = Machine.class.getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(machine, machineId);
    }

    @Test
    void shouldThrowResourceNotFoundForUnknownMachine() {
        when(machineRepository.findByMachineCode("UNKNOWN")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getForecast("UNKNOWN"))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(predictionRepository, mlPredictionClient);
    }

    @Test
    void shouldReturnInsufficientDataWhenFewerThanFiveValidPredictions() {
        when(machineRepository.findByMachineCode("M001")).thenReturn(Optional.of(machine));
        Instant now = Instant.now();
        when(predictionRepository.findTop300ByMachineIdOrderByTsDesc(machineId)).thenReturn(List.of(
                new Prediction(machine, now.minusSeconds(120), "NORMAL", 0.1, 0.9, 85.0, "v2"),
                new Prediction(machine, now.minusSeconds(60), "NORMAL", 0.1, 0.9, 84.0, "v2"),
                new Prediction(machine, now, "NORMAL", 0.1, 0.9, 120.0, "v2") // invalid > 100
        ));

        MachineForecastResponse response = service.getForecast("M001");

        assertThat(response.available()).isFalse();
        assertThat(response.status()).isEqualTo("INSUFFICIENT_DATA");
        assertThat(response.sampleCount()).isEqualTo(2);
        verifyNoInteractions(mlPredictionClient);
    }

    @Test
    void shouldReturnStaleDataWhenLatestPredictionOlderThan24Hours() {
        when(machineRepository.findByMachineCode("M001")).thenReturn(Optional.of(machine));
        Instant old = Instant.now().minus(Duration.ofHours(30));
        when(predictionRepository.findTop300ByMachineIdOrderByTsDesc(machineId)).thenReturn(List.of(
                new Prediction(machine, old.minusSeconds(240), "NORMAL", 0.1, 0.9, 85.0, "v2"),
                new Prediction(machine, old.minusSeconds(180), "NORMAL", 0.1, 0.9, 84.5, "v2"),
                new Prediction(machine, old.minusSeconds(120), "NORMAL", 0.1, 0.9, 84.0, "v2"),
                new Prediction(machine, old.minusSeconds(60), "NORMAL", 0.1, 0.9, 83.5, "v2"),
                new Prediction(machine, old, "NORMAL", 0.1, 0.9, 83.0, "v2")
        ));

        MachineForecastResponse response = service.getForecast("M001");

        assertThat(response.available()).isFalse();
        assertThat(response.status()).isEqualTo("STALE_DATA");
        assertThat(response.stale()).isTrue();
        verifyNoInteractions(mlPredictionClient);
    }

    @Test
    void shouldReturnForecastWhenMlServiceSucceeds() {
        when(machineRepository.findByMachineCode("M001")).thenReturn(Optional.of(machine));
        Instant now = Instant.now();
        when(predictionRepository.findTop300ByMachineIdOrderByTsDesc(machineId)).thenReturn(List.of(
                new Prediction(machine, now.minusSeconds(240), "NORMAL", 0.1, 0.9, 88.0, "v2"),
                new Prediction(machine, now.minusSeconds(180), "NORMAL", 0.1, 0.9, 87.0, "v2"),
                new Prediction(machine, now.minusSeconds(120), "NORMAL", 0.1, 0.9, 86.0, "v2"),
                new Prediction(machine, now.minusSeconds(60), "NORMAL", 0.1, 0.9, 85.0, "v2"),
                new Prediction(machine, now, "NORMAL", 0.1, 0.9, 84.0, "v2")
        ));

        MlForecastResponse mlResponse = new MlForecastResponse(
                "M001",
                true,
                "AVAILABLE",
                null,
                "Time-Based Linear Regression Baseline (scikit-learn)",
                15,
                84.0,
                now.toString(),
                79.0,
                -5.0,
                "DECLINING",
                1.5,
                -0.33,
                0.45,
                5,
                0,
                now.minusSeconds(240).toString(),
                now.toString(),
                now.toString(),
                List.of(),
                List.of(new MlForecastResponse.HealthPoint(now.plusSeconds(900).toString(), 79.0))
        );
        when(mlPredictionClient.forecast(any())).thenReturn(mlResponse);

        MachineForecastResponse response = service.getForecast("M001");

        assertThat(response.available()).isTrue();
        assertThat(response.status()).isEqualTo("AVAILABLE");
        assertThat(response.trend()).isEqualTo("DECLINING");
        assertThat(response.predictedHealthScore()).isEqualTo(79.0);
        assertThat(response.estimatedHealthChange()).isEqualTo(-5.0);
        assertThat(response.forecastPoints()).hasSize(1);
    }

    @Test
    void shouldThrow503WhenMlServiceIsUnavailable() {
        when(machineRepository.findByMachineCode("M001")).thenReturn(Optional.of(machine));
        Instant now = Instant.now();
        when(predictionRepository.findTop300ByMachineIdOrderByTsDesc(machineId)).thenReturn(List.of(
                new Prediction(machine, now.minusSeconds(240), "NORMAL", 0.1, 0.9, 88.0, "v2"),
                new Prediction(machine, now.minusSeconds(180), "NORMAL", 0.1, 0.9, 87.0, "v2"),
                new Prediction(machine, now.minusSeconds(120), "NORMAL", 0.1, 0.9, 86.0, "v2"),
                new Prediction(machine, now.minusSeconds(60), "NORMAL", 0.1, 0.9, 85.0, "v2"),
                new Prediction(machine, now, "NORMAL", 0.1, 0.9, 84.0, "v2")
        ));
        when(mlPredictionClient.forecast(any())).thenThrow(new ResourceAccessException("Connection refused"));

        assertThatThrownBy(() -> service.getForecast("M001"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("503 SERVICE_UNAVAILABLE");
    }
}
