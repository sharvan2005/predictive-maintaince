package com.pmp.predictivemaintenance.ai.service;

import com.pmp.predictivemaintenance.ai.tools.MachineHealthTool;
import com.pmp.predictivemaintenance.machine.Machine;
import com.pmp.predictivemaintenance.machine.MachineStatus;
import com.pmp.predictivemaintenance.machine.repository.MachineRepository;
import com.pmp.predictivemaintenance.prediction.Prediction;
import com.pmp.predictivemaintenance.prediction.repository.PredictionRepository;
import com.pmp.predictivemaintenance.telemetry.Telemetry;
import com.pmp.predictivemaintenance.telemetry.repository.TelemetryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = AiServiceManualIT.TestConfig.class)
public class AiServiceManualIT {

    private static final UUID DEMO_MACHINE_ID = UUID.fromString("f33de352-639c-4105-835e-16aaef7e2d82");

    @Configuration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class,
            FlywayAutoConfiguration.class
    })
    @ComponentScan(basePackageClasses = {AiService.class, MachineHealthTool.class})
    static class TestConfig {

        @Bean
        public MachineRepository machineRepository() {
            MachineRepository mock = Mockito.mock(MachineRepository.class);
            Machine m001 = new Machine("M001", "Demo Motor", "MOTOR", "Demo Plant");
            try {
                Field idField = Machine.class.getDeclaredField("id");
                idField.setAccessible(true);
                idField.set(m001, DEMO_MACHINE_ID);

                Field statusField = Machine.class.getDeclaredField("status");
                statusField.setAccessible(true);
                statusField.set(m001, MachineStatus.ACTIVE);
            } catch (Exception ignored) {}

            Mockito.when(mock.findByMachineCode("M001")).thenReturn(Optional.of(m001));
            Mockito.when(mock.findByMachineCode("m001")).thenReturn(Optional.of(m001));
            return mock;
        }

        @Bean
        public PredictionRepository predictionRepository() {
            PredictionRepository mock = Mockito.mock(PredictionRepository.class);
            Machine m001 = new Machine("M001", "Demo Motor", "MOTOR", "Demo Plant");
            Prediction p = new Prediction(m001, Instant.now(), "NORMAL", 0.01, 0.99, 84.71, "v2");
            Mockito.when(mock.findTop1ByMachineIdOrderByTsDesc(DEMO_MACHINE_ID)).thenReturn(List.of(p));
            return mock;
        }

        @Bean
        public TelemetryRepository telemetryRepository() {
            TelemetryRepository mock = Mockito.mock(TelemetryRepository.class);
            Telemetry t = new Telemetry(DEMO_MACHINE_ID, Instant.now(), 1.85, 62.4, 11.2, 4.3);
            Mockito.when(mock.findFirstByMachineIdOrderByTsDesc(DEMO_MACHINE_ID)).thenReturn(Optional.of(t));
            return mock;
        }
    }

    @Autowired
    private AiService aiService;

    static boolean hasApiKey() {
        return (System.getenv("GEMINI_API_KEY") != null && !System.getenv("GEMINI_API_KEY").isBlank())
                || Files.exists(Path.of(".env"))
                || Files.exists(Path.of("../.env"))
                || Files.exists(Path.of("backend/.env"));
    }

    @Test
    @EnabledIf("hasApiKey")
    public void testGeminiChat_conversationalPrompt() {
        String response = aiService.chat("Explain the concept of predictive maintenance in 2 concise sentences.");
        
        assertThat(response).isNotNull();
        assertThat(response).doesNotContain("Error:");
        assertThat(response).containsIgnoringCase("maintenance");
        
        System.out.println("Gemini Conversational Response:\n" + response);
    }

    @Test
    @EnabledIf("hasApiKey")
    public void testGeminiToolCalling_whenQueryingMachineHealth() {
        String response = aiService.chat("What is the current health status of machine M001?");
        
        assertThat(response).isNotNull();
        assertThat(response).doesNotContain("Error:");
        assertThat(response).containsIgnoringCase("M001");
        // Verify real metrics returned from MachineHealthTool are reflected in Gemini's answer
        assertThat(response).containsAnyOf("84", "84.71", "84.7", "NORMAL", "HEALTHY");

        System.out.println("Gemini Tool-Calling Response (Real Data):\n" + response);
    }

    @Test
    @EnabledIf("hasApiKey")
    public void testGeminiToolCalling_whenMachineNotFound() {
        String response = aiService.chat("What is the current health status of machine NON_EXISTENT_999?");
        
        assertThat(response).isNotNull();
        assertThat(response).doesNotContain("Error:");
        assertThat(response).containsAnyOf("not found", "does not exist", "unable to find", "unknown", "NON_EXISTENT_999");

        System.out.println("Gemini Unknown Machine Response:\n" + response);
    }
}
