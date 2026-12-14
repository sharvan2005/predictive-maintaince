
package com.pmp.predictivemaintenance.ai.service;

import com.pmp.predictivemaintenance.ai.rag.DocumentRetrievalService;
import com.pmp.predictivemaintenance.ai.tools.MachineForecastTool;
import com.pmp.predictivemaintenance.ai.tools.MachineHealthTool;
import com.pmp.predictivemaintenance.ai.tools.MaintenanceKnowledgeTool;
import com.pmp.predictivemaintenance.prediction.service.HealthForecastService;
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

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;

import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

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

    private static final UUID DEMO_MACHINE_ID =
            UUID.fromString(
                    "f33de352-639c-4105-835e-16aaef7e2d82"
            );

    @Configuration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class,
            FlywayAutoConfiguration.class,
            org.springframework.ai.vectorstore.pgvector.autoconfigure
                    .PgVectorStoreAutoConfiguration.class
    })
    @Import({
            AiService.class,
            MachineHealthTool.class,
            MaintenanceKnowledgeTool.class,
            MachineForecastTool.class
    })
    static class TestConfig {

        // ---------------------------------------------------------
        // In-memory conversation memory for integration testing
        // ---------------------------------------------------------

        @Bean
        public ChatMemory chatMemory() {

            return MessageWindowChatMemory.builder()
                    .chatMemoryRepository(
                            new InMemoryChatMemoryRepository()
                    )
                    .maxMessages(20)
                    .build();
        }

        // ---------------------------------------------------------
        // Mock RAG retrieval service
        // ---------------------------------------------------------

        @Bean
        public DocumentRetrievalService documentRetrievalService() {

            DocumentRetrievalService mock =
                    Mockito.mock(DocumentRetrievalService.class);

            Mockito.when(
                    mock.retrieveRelevantDocuments(
                            Mockito.anyString()
                    )
            ).thenReturn(List.of());

            return mock;
        }

        @Bean
        public HealthForecastService healthForecastService() {
            return Mockito.mock(HealthForecastService.class);
        }

        // ---------------------------------------------------------
        // Mock machine repository
        // ---------------------------------------------------------

        @Bean
        public MachineRepository machineRepository() {

            MachineRepository mock =
                    Mockito.mock(MachineRepository.class);

            Machine m001 = new Machine(
                    "M001",
                    "Demo Motor",
                    "MOTOR",
                    "Demo Plant"
            );

            try {

                Field idField =
                        Machine.class.getDeclaredField("id");

                idField.setAccessible(true);

                idField.set(m001, DEMO_MACHINE_ID);

                Field statusField =
                        Machine.class.getDeclaredField("status");

                statusField.setAccessible(true);

                statusField.set(
                        m001,
                        MachineStatus.ACTIVE
                );

            } catch (Exception e) {

                throw new IllegalStateException(
                        "Failed to initialise demo machine",
                        e
                );
            }

            Mockito.when(
                    mock.findByMachineCode("M001")
            ).thenReturn(Optional.of(m001));

            Mockito.when(
                    mock.findByMachineCode("m001")
            ).thenReturn(Optional.of(m001));

            return mock;
        }

        // ---------------------------------------------------------
        // Mock prediction repository
        // ---------------------------------------------------------

        @Bean
        public PredictionRepository predictionRepository() {

            PredictionRepository mock =
                    Mockito.mock(PredictionRepository.class);

            Machine m001 = new Machine(
                    "M001",
                    "Demo Motor",
                    "MOTOR",
                    "Demo Plant"
            );

            Prediction p = new Prediction(
                    m001,
                    Instant.now(),
                    "NORMAL",
                    0.01,
                    0.99,
                    84.71,
                    "v2"
            );

            Mockito.when(
                    mock.findTop1ByMachineIdOrderByTsDesc(
                            DEMO_MACHINE_ID
                    )
            ).thenReturn(List.of(p));

            return mock;
        }

        // ---------------------------------------------------------
        // Mock telemetry repository
        // ---------------------------------------------------------

        @Bean
        public TelemetryRepository telemetryRepository() {

            TelemetryRepository mock =
                    Mockito.mock(TelemetryRepository.class);

            Telemetry t = new Telemetry(
                    DEMO_MACHINE_ID,
                    Instant.now(),
                    1.85,
                    62.4,
                    11.2,
                    4.3
            );

            Mockito.when(
                    mock.findFirstByMachineIdOrderByTsDesc(
                            DEMO_MACHINE_ID
                    )
            ).thenReturn(Optional.of(t));

            return mock;
        }
    }

    @Autowired
    private AiService aiService;

    // -------------------------------------------------------------
    // Gemini API key availability check
    // -------------------------------------------------------------

    static boolean hasApiKey() {

        return (
                System.getenv("GEMINI_API_KEY") != null
                        && !System.getenv("GEMINI_API_KEY").isBlank()
        )
                || Files.exists(Path.of(".env"))
                || Files.exists(Path.of("../.env"))
                || Files.exists(Path.of("backend/.env"));
    }

    // -------------------------------------------------------------
    // Generate unique conversation IDs
    // -------------------------------------------------------------

    private String newConversationId() {

        return UUID.randomUUID().toString();
    }

    // -------------------------------------------------------------
    // Test 1: General conversational prompt
    // -------------------------------------------------------------

    @Test
    @EnabledIf("hasApiKey")
    public void testGeminiChat_conversationalPrompt() {

        String conversationId = newConversationId();

        String response = aiService.chat(
                "Explain the concept of predictive maintenance "
                        + "in 2 concise sentences.",
                conversationId
        );

        assertThat(response).isNotNull();

        assertThat(response).doesNotContain("Error:");

        assertThat(response)
                .containsIgnoringCase("maintenance");

        System.out.println(
                "Gemini Conversational Response:\n"
                        + response
        );
    }

    // -------------------------------------------------------------
    // Test 2: Machine-health tool calling
    // -------------------------------------------------------------

    @Test
    @EnabledIf("hasApiKey")
    public void testGeminiToolCalling_whenQueryingMachineHealth() {

        String conversationId = newConversationId();

        String response = aiService.chat(
                "What is the current health status of machine M001?",
                conversationId
        );

        assertThat(response).isNotNull();

        assertThat(response).doesNotContain("Error:");

        assertThat(response).containsIgnoringCase("M001");

        // Verify that the mocked machine metrics returned
        // by MachineHealthTool are reflected in Gemini's answer.

        assertThat(response).containsAnyOf(
                "84",
                "84.71",
                "84.7",
                "NORMAL",
                "HEALTHY"
        );

        System.out.println(
                "Gemini Tool-Calling Response (Mocked Data):\n"
                        + response
        );
    }

    // -------------------------------------------------------------
    // Test 3: Unknown machine
    // -------------------------------------------------------------

    @Test
    @EnabledIf("hasApiKey")
    public void testGeminiToolCalling_whenMachineNotFound() {

        String conversationId = newConversationId();

        String response = aiService.chat(
                "What is the current health status of machine "
                        + "NON_EXISTENT_999?",
                conversationId
        );

        assertThat(response).isNotNull();

        assertThat(response).doesNotContain("Error:");

        assertThat(response).containsAnyOf(
                "not found",
                "does not exist",
                "unable to find",
                "unknown",
                "NON_EXISTENT_999"
        );

        System.out.println(
                "Gemini Unknown Machine Response:\n"
                        + response
        );
    }

    // -------------------------------------------------------------
    // Test 4: Conversation memory and follow-up questions
    // -------------------------------------------------------------

    @Test
    @EnabledIf("hasApiKey")
    public void testGeminiChat_conversationMemory() {

        String conversationId = newConversationId();

        // Establish the machine context.

        String firstResponse = aiService.chat(
                "What is the current health status of machine M001?",
                conversationId
        );

        assertThat(firstResponse).isNotBlank();

        assertThat(firstResponse)
                .containsIgnoringCase("M001");

        // Follow-up question intentionally omits the machine code.

        String secondResponse = aiService.chat(
                "What is its current temperature?",
                conversationId
        );

        assertThat(secondResponse).isNotBlank();

        assertThat(secondResponse)
                .doesNotContain("Error:");

        assertThat(secondResponse).contains("62.4");

        System.out.println(
                "Conversation ID: " + conversationId
        );

        System.out.println(
                "First Response:\n" + firstResponse
        );

        System.out.println(
                "Follow-up Response:\n" + secondResponse
        );
    }

    // -------------------------------------------------------------
    // Test 5: Conversation memory isolation
    // -------------------------------------------------------------

    @Test
    @EnabledIf("hasApiKey")
    public void testGeminiChat_conversationIsolation() {

        String firstConversationId = newConversationId();

        String secondConversationId = newConversationId();

        String firstResponse = aiService.chat(
                "Remember that we are discussing machine M001.",
                firstConversationId
        );

        assertThat(firstResponse).isNotBlank();

        // A separate conversation should not have access
        // to the previous conversation's context.

        String secondResponse = aiService.chat(
                "Which machine were we discussing?",
                secondConversationId
        );

        assertThat(secondResponse).isNotBlank();

        assertThat(secondResponse)
                .doesNotContainIgnoringCase("M001");

        System.out.println(
                "Conversation Isolation Response:\n"
                        + secondResponse
        );
    }
}
