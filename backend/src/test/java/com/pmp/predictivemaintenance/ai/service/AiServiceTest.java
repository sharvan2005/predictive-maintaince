
package com.pmp.predictivemaintenance.ai.service;

import com.pmp.predictivemaintenance.ai.tools.MachineForecastTool;
import com.pmp.predictivemaintenance.ai.tools.MaintenanceKnowledgeTool;
import com.pmp.predictivemaintenance.ai.tools.MachineHealthTool;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;

import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/**
 * Unit tests for {@link AiService} error-handling paths,
 * tool registration, and conversation memory configuration.
 *
 * The real Gemini API is NOT called. All tests use a mock
 * {@link ChatClient} so they run in CI without
 * {@code GEMINI_API_KEY}.
 */
class AiServiceTest {

    private ChatClient chatClient;
    private ChatClient.Builder chatClientBuilder;

    private MachineHealthTool machineHealthTool;
    private MaintenanceKnowledgeTool maintenanceKnowledgeTool;
    private MachineForecastTool machineForecastTool;

    private ChatMemory chatMemory;

    private AiService aiService;

    private static final String CONVERSATION_ID = "test-session-001";

    @BeforeEach
    void setUp() {

        chatClient = mock(ChatClient.class);

        chatClientBuilder = mock(ChatClient.Builder.class);

        machineHealthTool = mock(MachineHealthTool.class);

        maintenanceKnowledgeTool =
                mock(MaintenanceKnowledgeTool.class);

        machineForecastTool = mock(MachineForecastTool.class);

        chatMemory = mock(ChatMemory.class);

        when(chatClientBuilder.build()).thenReturn(chatClient);

        aiService = new AiService(
                chatClientBuilder,
                machineHealthTool,
                maintenanceKnowledgeTool,
                machineForecastTool,
                chatMemory
        );
    }

    // ------------------------------------------------------------------
    // Helper: make chatClient.prompt() throw a given exception
    // ------------------------------------------------------------------

    private void whenPromptThrows(RuntimeException ex) {
        when(chatClient.prompt()).thenThrow(ex);
    }

    // ------------------------------------------------------------------
    // Auth errors -> GeminiAuthException
    // ------------------------------------------------------------------

    @Test
    void shouldThrowGeminiAuthException_onApiKeyInvalidMessage() {

        whenPromptThrows(new RuntimeException(
                "400 . API key not valid. Please pass a valid API key."
        ));

        assertThatThrownBy(() ->
                aiService.chat("hello", CONVERSATION_ID))
                .isInstanceOf(AiService.GeminiAuthException.class)
                .hasMessageContaining("invalid or has been revoked");
    }

    @Test
    void shouldThrowGeminiAuthException_on401() {

        whenPromptThrows(
                new RuntimeException("401 Unauthorized")
        );

        assertThatThrownBy(() ->
                aiService.chat("hello", CONVERSATION_ID))
                .isInstanceOf(AiService.GeminiAuthException.class);
    }

    @Test
    void shouldThrowGeminiAuthException_onApiKeyInvalidEnumValue() {

        whenPromptThrows(new RuntimeException(
                "INVALID_ARGUMENT: API_KEY_INVALID"
        ));

        assertThatThrownBy(() ->
                aiService.chat("hello", CONVERSATION_ID))
                .isInstanceOf(AiService.GeminiAuthException.class);
    }

    // ------------------------------------------------------------------
    // Model not found -> GeminiModelException
    // ------------------------------------------------------------------

    @Test
    void shouldThrowGeminiModelException_on404() {

        whenPromptThrows(
                new RuntimeException("404 Model not found")
        );

        assertThatThrownBy(() ->
                aiService.chat("hello", CONVERSATION_ID))
                .isInstanceOf(AiService.GeminiModelException.class)
                .hasMessageContaining("model is not available");
    }

    // ------------------------------------------------------------------
    // Quota errors -> GeminiQuotaException
    // ------------------------------------------------------------------

    @Test
    void shouldThrowGeminiQuotaException_on429() {

        whenPromptThrows(
                new RuntimeException("429 Too Many Requests")
        );

        assertThatThrownBy(() ->
                aiService.chat("hello", CONVERSATION_ID))
                .isInstanceOf(AiService.GeminiQuotaException.class)
                .hasMessageContaining("quota or rate limit exceeded");
    }

    @Test
    void shouldThrowGeminiQuotaException_onQuotaKeyword() {

        whenPromptThrows(new RuntimeException(
                "RESOURCE_EXHAUSTED: quota exceeded"
        ));

        assertThatThrownBy(() ->
                aiService.chat("hello", CONVERSATION_ID))
                .isInstanceOf(AiService.GeminiQuotaException.class);
    }

    // ------------------------------------------------------------------
    // Unknown errors -> GeminiCommunicationException
    // ------------------------------------------------------------------

    @Test
    void shouldThrowGeminiCommunicationException_onUnknownError() {

        whenPromptThrows(
                new RuntimeException("Connection reset by peer")
        );

        assertThatThrownBy(() ->
                aiService.chat("hello", CONVERSATION_ID))
                .isInstanceOf(
                        AiService.GeminiCommunicationException.class)
                .hasMessageContaining(
                        "Communication with the Gemini API failed"
                );
    }

    // ------------------------------------------------------------------
    // Successful chat, memory advisor, and registration of both AI tools
    // ------------------------------------------------------------------

    @Test
    void shouldReturnChatResponse_andRegisterBothTools() {

        ChatClient.ChatClientRequestSpec requestSpec =
                mock(ChatClient.ChatClientRequestSpec.class);

        ChatClient.CallResponseSpec callSpec =
                mock(ChatClient.CallResponseSpec.class);

        ChatClient.AdvisorSpec advisorSpec =
                mock(ChatClient.AdvisorSpec.class);

        when(chatClient.prompt()).thenReturn(requestSpec);

        when(requestSpec.system(anyString()))
                .thenReturn(requestSpec);

        when(requestSpec.user("Explain predictive maintenance"))
                .thenReturn(requestSpec);

        // Register the conversation memory advisor.

        when(requestSpec.advisors(
                any(MessageChatMemoryAdvisor.class)
        )).thenReturn(requestSpec);

        // Execute the advisor configuration callback so that
        // the conversation ID can be verified.

        when(requestSpec.advisors(
                org.mockito.ArgumentMatchers
                        .<Consumer<ChatClient.AdvisorSpec>>any()
        )).thenAnswer(invocation -> {

            Consumer<ChatClient.AdvisorSpec> consumer =
                    invocation.getArgument(0);

            consumer.accept(advisorSpec);

            return requestSpec;
        });

        when(advisorSpec.param(anyString(), any()))
                .thenReturn(advisorSpec);

        // Register both machine-health and RAG tools.

        when(requestSpec.tools(
                machineHealthTool,
                maintenanceKnowledgeTool,
                machineForecastTool
        )).thenReturn(requestSpec);

        when(requestSpec.call()).thenReturn(callSpec);

        when(callSpec.content()).thenReturn(
                "Predictive maintenance monitors condition to prevent failures."
        );

        String response = aiService.chat(
                "Explain predictive maintenance",
                CONVERSATION_ID
        );

        assertThat(response).isEqualTo(
                "Predictive maintenance monitors condition to prevent failures."
        );

        // Verify both tools are registered.

        verify(requestSpec).tools(
                machineHealthTool,
                maintenanceKnowledgeTool,
                machineForecastTool
        );

        // Verify the conversation memory advisor is registered.

        verify(requestSpec).advisors(
                any(MessageChatMemoryAdvisor.class)
        );

        // Verify the correct conversation ID is supplied.

        verify(advisorSpec).param(
                ChatMemory.CONVERSATION_ID,
                CONVERSATION_ID
        );

        verify(requestSpec).call();

        verify(callSpec).content();
    }

    // ------------------------------------------------------------------
    // Original cause is always preserved in the exception chain
    // ------------------------------------------------------------------

    @Test
    void shouldPreserveOriginalCause() {

        RuntimeException root =
                new RuntimeException("400 API key not valid");

        whenPromptThrows(root);

        assertThatThrownBy(() ->
                aiService.chat("test", CONVERSATION_ID))
                .isInstanceOf(AiService.GeminiAuthException.class)
                .cause()
                .isSameAs(root);
    }
}
