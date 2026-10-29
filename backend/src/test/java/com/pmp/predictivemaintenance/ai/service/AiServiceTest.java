package com.pmp.predictivemaintenance.ai.service;

import com.pmp.predictivemaintenance.ai.tools.MachineHealthTool;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link AiService} error-handling paths.
 *
 * <p>The real Gemini API is NOT called. All tests use a mock {@link ChatClient}
 * so they run in CI without {@code GEMINI_API_KEY}.
 */
class AiServiceTest {

    private ChatClient chatClient;
    private ChatClient.Builder chatClientBuilder;
    private MachineHealthTool machineHealthTool;
    private AiService aiService;

    @BeforeEach
    void setUp() {
        chatClient = mock(ChatClient.class);
        chatClientBuilder = mock(ChatClient.Builder.class);
        machineHealthTool = mock(MachineHealthTool.class);

        when(chatClientBuilder.build()).thenReturn(chatClient);
        aiService = new AiService(chatClientBuilder, machineHealthTool);
    }

    // ------------------------------------------------------------------
    // Helper: make chatClient.prompt() throw a given exception
    // ------------------------------------------------------------------

    private void whenPromptThrows(RuntimeException ex) {
        when(chatClient.prompt()).thenThrow(ex);
    }

    // ------------------------------------------------------------------
    // Auth errors → GeminiAuthException
    // ------------------------------------------------------------------

    @Test
    void shouldThrowGeminiAuthException_onApiKeyInvalidMessage() {
        whenPromptThrows(new RuntimeException("400 . API key not valid. Please pass a valid API key."));

        assertThatThrownBy(() -> aiService.chat("hello"))
                .isInstanceOf(AiService.GeminiAuthException.class)
                .hasMessageContaining("invalid or has been revoked");
    }

    @Test
    void shouldThrowGeminiAuthException_on401() {
        whenPromptThrows(new RuntimeException("401 Unauthorized"));

        assertThatThrownBy(() -> aiService.chat("hello"))
                .isInstanceOf(AiService.GeminiAuthException.class);
    }

    @Test
    void shouldThrowGeminiAuthException_onApiKeyInvalidEnumValue() {
        whenPromptThrows(new RuntimeException("INVALID_ARGUMENT: API_KEY_INVALID"));

        assertThatThrownBy(() -> aiService.chat("hello"))
                .isInstanceOf(AiService.GeminiAuthException.class);
    }

    // ------------------------------------------------------------------
    // Model not found → GeminiModelException
    // ------------------------------------------------------------------

    @Test
    void shouldThrowGeminiModelException_on404() {
        whenPromptThrows(new RuntimeException("404 Model not found"));

        assertThatThrownBy(() -> aiService.chat("hello"))
                .isInstanceOf(AiService.GeminiModelException.class)
                .hasMessageContaining("model is not available");
    }

    // ------------------------------------------------------------------
    // Quota errors → GeminiQuotaException
    // ------------------------------------------------------------------

    @Test
    void shouldThrowGeminiQuotaException_on429() {
        whenPromptThrows(new RuntimeException("429 Too Many Requests"));

        assertThatThrownBy(() -> aiService.chat("hello"))
                .isInstanceOf(AiService.GeminiQuotaException.class)
                .hasMessageContaining("quota or rate limit exceeded");
    }

    @Test
    void shouldThrowGeminiQuotaException_onQuotaKeyword() {
        whenPromptThrows(new RuntimeException("RESOURCE_EXHAUSTED: quota exceeded"));

        assertThatThrownBy(() -> aiService.chat("hello"))
                .isInstanceOf(AiService.GeminiQuotaException.class);
    }

    // ------------------------------------------------------------------
    // Unknown errors → GeminiCommunicationException
    // ------------------------------------------------------------------

    @Test
    void shouldThrowGeminiCommunicationException_onUnknownError() {
        whenPromptThrows(new RuntimeException("Connection reset by peer"));

        assertThatThrownBy(() -> aiService.chat("hello"))
                .isInstanceOf(AiService.GeminiCommunicationException.class)
                .hasMessageContaining("Communication with the Gemini API failed");
    }

    // ------------------------------------------------------------------
    // Successful chat & tool registration
    // ------------------------------------------------------------------

    @Test
    void shouldReturnChatResponse_andRegisterMachineHealthTool() {
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec callSpec = mock(ChatClient.CallResponseSpec.class);

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user("Explain predictive maintenance")).thenReturn(requestSpec);
        when(requestSpec.tools(machineHealthTool)).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callSpec);
        when(callSpec.content()).thenReturn("Predictive maintenance monitors condition to prevent failures.");

        String response = aiService.chat("Explain predictive maintenance");

        assertThat(response).isEqualTo("Predictive maintenance monitors condition to prevent failures.");
        verify(requestSpec).tools(machineHealthTool);
    }

    // ------------------------------------------------------------------
    // Original cause is always preserved in the exception chain
    // ------------------------------------------------------------------

    @Test
    void shouldPreserveOriginalCause() {
        RuntimeException root = new RuntimeException("400 API key not valid");
        whenPromptThrows(root);

        assertThatThrownBy(() -> aiService.chat("test"))
                .isInstanceOf(AiService.GeminiAuthException.class)
                .cause()
                .isSameAs(root);
    }
}
