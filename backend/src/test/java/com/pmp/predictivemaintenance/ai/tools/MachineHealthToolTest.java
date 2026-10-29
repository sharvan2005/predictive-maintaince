package com.pmp.predictivemaintenance.ai.tools;

import com.pmp.predictivemaintenance.ai.dto.MachineHealth;
import com.pmp.predictivemaintenance.machine.Machine;
import com.pmp.predictivemaintenance.machine.MachineStatus;
import com.pmp.predictivemaintenance.machine.repository.MachineRepository;
import com.pmp.predictivemaintenance.prediction.Prediction;
import com.pmp.predictivemaintenance.prediction.repository.PredictionRepository;
import com.pmp.predictivemaintenance.telemetry.Telemetry;
import com.pmp.predictivemaintenance.telemetry.repository.TelemetryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MachineHealthToolTest {

    @Mock
    private MachineRepository machineRepository;

    @Mock
    private PredictionRepository predictionRepository;

    @Mock
    private TelemetryRepository telemetryRepository;

    private MachineHealthTool machineHealthTool;

    private Machine demoMachine;
    private UUID machineId;

    @BeforeEach
    void setUp() throws Exception {
        machineHealthTool = new MachineHealthTool(machineRepository, predictionRepository, telemetryRepository);

        machineId = UUID.randomUUID();
        demoMachine = new Machine("M001", "Demo Motor", "MOTOR", "Demo Plant");

        // Reflectively set id and status on demoMachine
        Field idField = Machine.class.getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(demoMachine, machineId);

        Field statusField = Machine.class.getDeclaredField("status");
        statusField.setAccessible(true);
        statusField.set(demoMachine, MachineStatus.ACTIVE);
    }

    @Test
    void shouldReturnFullHealthData_whenMachineAndPredictionAndTelemetryExist() {
        Instant now = Instant.now();
        Prediction prediction = new Prediction(demoMachine, now, "NORMAL", 0.01, 0.99, 84.71, "v2");

        Telemetry telemetry = new Telemetry(machineId, now, 1.85, 62.4, 11.2, 4.3);

        when(machineRepository.findByMachineCode("M001")).thenReturn(Optional.of(demoMachine));
        when(predictionRepository.findTop1ByMachineIdOrderByTsDesc(machineId)).thenReturn(List.of(prediction));
        when(telemetryRepository.findFirstByMachineIdOrderByTsDesc(machineId)).thenReturn(Optional.of(telemetry));

        MachineHealth result = machineHealthTool.getMachineHealth("M001");

        assertThat(result).isNotNull();
        assertThat(result.machineCode()).isEqualTo("M001");
        assertThat(result.healthScore()).isEqualTo(84.71);
        assertThat(result.failureProbability()).isEqualTo(0.01);
        assertThat(result.confidence()).isEqualTo(0.99);
        assertThat(result.faultType()).isEqualTo("NORMAL");
        assertThat(result.modelVersion()).isEqualTo("v2");
        assertThat(result.timestamp()).isEqualTo(now);
        assertThat(result.status()).isEqualTo("ACTIVE");
        assertThat(result.riskLevel()).isEqualTo("HEALTHY");

        assertThat(result.sensorData()).isNotNull();
        assertThat(result.sensorData().vibration()).isEqualTo(1.85);
        assertThat(result.sensorData().temperature()).isEqualTo(62.4);
        assertThat(result.sensorData().current()).isEqualTo(11.2);
        assertThat(result.sensorData().waterFlow()).isEqualTo(4.3);
    }

    @Test
    void shouldNormalizeMachineCode_whenCaseOrHyphenVaries() {
        when(machineRepository.findByMachineCode("m001")).thenReturn(Optional.empty());
        when(machineRepository.findByMachineCode("M001")).thenReturn(Optional.of(demoMachine));
        when(predictionRepository.findTop1ByMachineIdOrderByTsDesc(machineId)).thenReturn(Collections.emptyList());
        when(telemetryRepository.findFirstByMachineIdOrderByTsDesc(machineId)).thenReturn(Optional.empty());

        MachineHealth result = machineHealthTool.getMachineHealth("m001");

        assertThat(result).isNotNull();
        assertThat(result.machineCode()).isEqualTo("M001");
    }

    @Test
    void shouldNormalizeHyphenatedMachineCode() {
        when(machineRepository.findByMachineCode("M-001")).thenReturn(Optional.empty());
        when(machineRepository.findByMachineCode("M001")).thenReturn(Optional.of(demoMachine));
        when(predictionRepository.findTop1ByMachineIdOrderByTsDesc(machineId)).thenReturn(Collections.emptyList());
        when(telemetryRepository.findFirstByMachineIdOrderByTsDesc(machineId)).thenReturn(Optional.empty());

        MachineHealth result = machineHealthTool.getMachineHealth("M-001");

        assertThat(result).isNotNull();
        assertThat(result.machineCode()).isEqualTo("M001");
    }

    @Test
    void shouldReturnNotFound_whenMachineDoesNotExist() {
        when(machineRepository.findByMachineCode("UNKNOWN")).thenReturn(Optional.empty());

        MachineHealth result = machineHealthTool.getMachineHealth("UNKNOWN");

        assertThat(result).isNotNull();
        assertThat(result.machineCode()).isEqualTo("UNKNOWN");
        assertThat(result.status()).isEqualTo("NOT_FOUND");
        assertThat(result.healthScore()).isNull();
        assertThat(result.message()).contains("does not exist");
    }

    @Test
    void shouldHandleMissingPredictions_whenMachineExistsWithNoPredictions() {
        when(machineRepository.findByMachineCode("M001")).thenReturn(Optional.of(demoMachine));
        when(predictionRepository.findTop1ByMachineIdOrderByTsDesc(machineId)).thenReturn(Collections.emptyList());
        when(telemetryRepository.findFirstByMachineIdOrderByTsDesc(machineId)).thenReturn(Optional.empty());

        MachineHealth result = machineHealthTool.getMachineHealth("M001");

        assertThat(result).isNotNull();
        assertThat(result.machineCode()).isEqualTo("M001");
        assertThat(result.status()).isEqualTo("ACTIVE");
        assertThat(result.healthScore()).isNull();
        assertThat(result.failureProbability()).isNull();
        assertThat(result.sensorData()).isNull();
        assertThat(result.message()).contains("no predictive maintenance model predictions have been recorded yet");
    }

    @Test
    void shouldHandleMissingTelemetry_whenPredictionExistsWithoutTelemetry() {
        Instant now = Instant.now();
        Prediction prediction = new Prediction(demoMachine, now, "NORMAL", 0.05, 0.95, 75.0, "v2");

        when(machineRepository.findByMachineCode("M001")).thenReturn(Optional.of(demoMachine));
        when(predictionRepository.findTop1ByMachineIdOrderByTsDesc(machineId)).thenReturn(List.of(prediction));
        when(telemetryRepository.findFirstByMachineIdOrderByTsDesc(machineId)).thenReturn(Optional.empty());

        MachineHealth result = machineHealthTool.getMachineHealth("M001");

        assertThat(result).isNotNull();
        assertThat(result.healthScore()).isEqualTo(75.0);
        assertThat(result.riskLevel()).isEqualTo("LOW");
        assertThat(result.sensorData()).isNull();
    }

    @Test
    void shouldHandleUnderlyingServiceFailureGracefully() {
        when(machineRepository.findByMachineCode("M001"))
                .thenThrow(new QueryTimeoutException("Database connection timed out"));

        MachineHealth result = machineHealthTool.getMachineHealth("M001");

        assertThat(result).isNotNull();
        assertThat(result.status()).isEqualTo("ERROR");
        assertThat(result.message()).contains("Database connection timed out");
    }

    @Test
    void shouldHandleEmptyOrBlankMachineCode() {
        MachineHealth resultEmpty = machineHealthTool.getMachineHealth("");
        assertThat(resultEmpty.status()).isEqualTo("NOT_FOUND");

        MachineHealth resultNull = machineHealthTool.getMachineHealth(null);
        assertThat(resultNull.status()).isEqualTo("NOT_FOUND");
    }

    @Test
    void shouldAssignCorrectRiskLevels() {
        // Critical: < 20
        Prediction pCritical = new Prediction(demoMachine, Instant.now(), "BEARING_FAULT", 0.9, 0.95, 15.0, "v2");
        when(machineRepository.findByMachineCode("M001")).thenReturn(Optional.of(demoMachine));
        when(predictionRepository.findTop1ByMachineIdOrderByTsDesc(machineId)).thenReturn(List.of(pCritical));
        when(telemetryRepository.findFirstByMachineIdOrderByTsDesc(machineId)).thenReturn(Optional.empty());

        MachineHealth result = machineHealthTool.getMachineHealth("M001");
        assertThat(result.riskLevel()).isEqualTo("CRITICAL");
    }
}
