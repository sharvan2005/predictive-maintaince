
package com.pmp.predictivemaintenance.ai.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pmp.predictivemaintenance.ai.dto.ChatRequest;
import com.pmp.predictivemaintenance.ai.service.AiService;
import com.pmp.predictivemaintenance.ai.tools.MachineHealthTool;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;

import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.*;

import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AiChatControllerTest {

    @Mock
    private AiService aiService;

    @Mock
    private MachineHealthTool machineHealthTool;

    private MockMvc mockMvc;

    private ObjectMapper objectMapper;

    private static final String BASE_URL =
            "/api/v1/ai/chat";

    private static final String CONVERSATION_ID =
            "test-session-001";

    @BeforeEach
    void setUp() {

        AiController controller = new AiController(
                aiService,
                machineHealthTool
        );

        mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .build();

        objectMapper = new ObjectMapper();
    }

    // Test 1: Valid POST chat request

    @Test
    void shouldReturnStructuredChatResponse()
            throws Exception {

        String message =
                "What is the health status of machine M001?";

        String answer =
                "Machine M001 has a health score of 84.71.";

        ChatRequest request = new ChatRequest(
                CONVERSATION_ID,
                message
        );

        when(aiService.chat(message, CONVERSATION_ID))
                .thenReturn(answer);

        mockMvc.perform(
                        post(BASE_URL)
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(
                                        objectMapper
                                                .writeValueAsString(request)
                                )
                )

                .andExpect(status().isOk())

                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))

                .andExpect(jsonPath("$.conversationId")
                        .value(CONVERSATION_ID))

                .andExpect(jsonPath("$.answer")
                        .value(answer))

                .andExpect(jsonPath("$.timestamp")
                        .exists());

        verify(aiService).chat(
                message,
                CONVERSATION_ID
        );
    }

    // Test 2: Follow-up using the same conversation ID

    @Test
    void shouldSupportFollowUpQuestions()
            throws Exception {

        String firstMessage =
                "What is the health status of machine M001?";

        String secondMessage =
                "What is its current temperature?";

        when(aiService.chat(
                firstMessage,
                CONVERSATION_ID
        )).thenReturn(
                "Machine M001 is healthy."
        );

        when(aiService.chat(
                secondMessage,
                CONVERSATION_ID
        )).thenReturn(
                "The current temperature is 62.4 degrees Celsius."
        );

        ChatRequest firstRequest = new ChatRequest(
                CONVERSATION_ID,
                firstMessage
        );

        ChatRequest secondRequest = new ChatRequest(
                CONVERSATION_ID,
                secondMessage
        );

        mockMvc.perform(
                        post(BASE_URL)
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(
                                        objectMapper.writeValueAsString(
                                                firstRequest
                                        )
                                )
                )

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.conversationId")
                        .value(CONVERSATION_ID));

        mockMvc.perform(
                        post(BASE_URL)
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(
                                        objectMapper.writeValueAsString(
                                                secondRequest
                                        )
                                )
                )

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.conversationId")
                        .value(CONVERSATION_ID))

                .andExpect(jsonPath("$.answer")
                        .value(
                                "The current temperature is "
                                        + "62.4 degrees Celsius."
                        ));

        verify(aiService).chat(
                firstMessage,
                CONVERSATION_ID
        );

        verify(aiService).chat(
                secondMessage,
                CONVERSATION_ID
        );
    }

    // Test 3: Reject blank message

    @Test
    void shouldRejectBlankMessage()
            throws Exception {

        ChatRequest request = new ChatRequest(
                CONVERSATION_ID,
                ""
        );

        mockMvc.perform(
                        post(BASE_URL)
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(
                                        objectMapper.writeValueAsString(
                                                request
                                        )
                                )
                )

                .andExpect(status().isBadRequest());

        verifyNoInteractions(aiService);
    }

    // Test 4: Reject missing message

    @Test
    void shouldRejectMissingMessage()
            throws Exception {

        String requestBody = """
                {
                    "conversationId": "test-session-001"
                }
                """;

        mockMvc.perform(
                        post(BASE_URL)
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(requestBody)
                )

                .andExpect(status().isBadRequest());

        verifyNoInteractions(aiService);
    }

    // Test 5: Reject whitespace-only message

    @Test
    void shouldRejectWhitespaceOnlyMessage()
            throws Exception {

        ChatRequest request = new ChatRequest(
                CONVERSATION_ID,
                "     "
        );

        mockMvc.perform(
                        post(BASE_URL)
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(
                                        objectMapper.writeValueAsString(
                                                request
                                        )
                                )
                )

                .andExpect(status().isBadRequest());

        verifyNoInteractions(aiService);
    }

    // Test 6: Reject blank conversation ID

    @Test
    void shouldRejectBlankConversationId()
            throws Exception {

        ChatRequest request = new ChatRequest(
                "",
                "Hello"
        );

        mockMvc.perform(
                        post(BASE_URL)
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(
                                        objectMapper.writeValueAsString(
                                                request
                                        )
                                )
                )

                .andExpect(status().isBadRequest());

        verifyNoInteractions(aiService);
    }

    // Test 7: Reject missing conversation ID

    @Test
    void shouldRejectMissingConversationId()
            throws Exception {

        String requestBody = """
                {
                    "message": "Hello"
                }
                """;

        mockMvc.perform(
                        post(BASE_URL)
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(requestBody)
                )

                .andExpect(status().isBadRequest());

        verifyNoInteractions(aiService);
    }

    // Test 8: Reject excessively long conversation ID

    @Test
    void shouldRejectLongConversationId()
            throws Exception {

        ChatRequest request = new ChatRequest(
                "a".repeat(37),
                "Hello"
        );

        mockMvc.perform(
                        post(BASE_URL)
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(
                                        objectMapper.writeValueAsString(
                                                request
                                        )
                                )
                )

                .andExpect(status().isBadRequest());

        verifyNoInteractions(aiService);
    }

    // Test 9: Reject excessively long message

    @Test
    void shouldRejectLongMessage()
            throws Exception {

        ChatRequest request = new ChatRequest(
                CONVERSATION_ID,
                "a".repeat(10001)
        );

        mockMvc.perform(
                        post(BASE_URL)
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(
                                        objectMapper.writeValueAsString(
                                                request
                                        )
                                )
                )

                .andExpect(status().isBadRequest());

        verifyNoInteractions(aiService);
    }

    // Test 10: Reject empty request body

    @Test
    void shouldRejectEmptyRequestBody()
            throws Exception {

        mockMvc.perform(
                        post(BASE_URL)
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                )

                .andExpect(status().isBadRequest());

        verifyNoInteractions(aiService);
    }

    // Test 11: Reject malformed JSON

    @Test
    void shouldRejectMalformedJson()
            throws Exception {

        String invalidJson =
                "{\"conversationId\":";

        mockMvc.perform(
                        post(BASE_URL)
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(invalidJson)
                )

                .andExpect(status().isBadRequest());

        verifyNoInteractions(aiService);
    }

    // Test 12: Verify existing GET endpoint still works

    @Test
    void shouldSupportExistingGetChatEndpoint()
            throws Exception {

        String message = "Hello";

        String answer =
                "Hello! How can I assist you with predictive maintenance?";

        when(aiService.chat(
                message,
                CONVERSATION_ID
        )).thenReturn(answer);

        mockMvc.perform(
                        get(BASE_URL)
                                .param("message", message)
                                .param(
                                        "conversationId",
                                        CONVERSATION_ID
                                )
                )

                .andExpect(status().isOk())

                .andExpect(content().string(answer));

        verify(aiService).chat(
                message,
                CONVERSATION_ID
        );
    }
}
