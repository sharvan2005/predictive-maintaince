
package com.pmp.predictivemaintenance.ai.controller;

import com.pmp.predictivemaintenance.ai.dto.ConversationMessage;
import com.pmp.predictivemaintenance.ai.dto.ConversationResponse;
import com.pmp.predictivemaintenance.ai.service.ConversationService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.*;

import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.*;

import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class ConversationControllerTest {

    @Mock
    private ConversationService conversationService;

    private MockMvc mockMvc;

    private static final String BASE_URL =
            "/api/v1/ai/conversations";

    private static final String CONVERSATION_ID =
            "test-conversation-001";

    @BeforeEach
    void setUp() {

        ConversationController controller =
                new ConversationController(
                        conversationService
                );

        mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .build();
    }

    // Test 1: Create a conversation

    @Test
    void shouldCreateConversation() throws Exception {

        when(conversationService.createConversation())
                .thenReturn(CONVERSATION_ID);

        mockMvc.perform(post(BASE_URL))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.conversationId")
                        .value(CONVERSATION_ID))

                .andExpect(jsonPath("$.message")
                        .value(
                                "Conversation ID generated successfully"
                        ));

        verify(conversationService).createConversation();
    }

    // Test 2: Retrieve all conversations

    @Test
    void shouldReturnAllConversations() throws Exception {

        when(conversationService.getAllConversationIds())
                .thenReturn(List.of(
                        "conversation-001",
                        "conversation-002"
                ));

        mockMvc.perform(get(BASE_URL))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.conversationCount")
                        .value(2))

                .andExpect(jsonPath("$.conversationIds[0]")
                        .value("conversation-001"))

                .andExpect(jsonPath("$.conversationIds[1]")
                        .value("conversation-002"));

        verify(conversationService)
                .getAllConversationIds();
    }

    // Test 3: Retrieve empty conversation list

    @Test
    void shouldReturnEmptyConversationList() throws Exception {

        when(conversationService.getAllConversationIds())
                .thenReturn(List.of());

        mockMvc.perform(get(BASE_URL))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.conversationCount")
                        .value(0))

                .andExpect(jsonPath("$.conversationIds")
                        .isEmpty());
    }

    // Test 4: Retrieve conversation messages

    @Test
    void shouldReturnConversationMessages() throws Exception {

        ConversationResponse response =
                new ConversationResponse(
                        CONVERSATION_ID,
                        2,
                        List.of(
                                new ConversationMessage(
                                        "USER",
                                        "What is the health of M001?"
                                ),
                                new ConversationMessage(
                                        "ASSISTANT",
                                        "Machine M001 is healthy."
                                )
                        )
                );

        when(conversationService.conversationExists(
                CONVERSATION_ID
        )).thenReturn(true);

        when(conversationService.getConversation(
                CONVERSATION_ID
        )).thenReturn(response);

        mockMvc.perform(
                        get(BASE_URL + "/" + CONVERSATION_ID)
                )

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.conversationId")
                        .value(CONVERSATION_ID))

                .andExpect(jsonPath("$.messageCount")
                        .value(2))

                .andExpect(jsonPath("$.messages[0].role")
                        .value("USER"))

                .andExpect(jsonPath("$.messages[0].content")
                        .value("What is the health of M001?"))

                .andExpect(jsonPath("$.messages[1].role")
                        .value("ASSISTANT"))

                .andExpect(jsonPath("$.messages[1].content")
                        .value("Machine M001 is healthy."));

        verify(conversationService)
                .getConversation(CONVERSATION_ID);
    }

    // Test 5: Return 404 for unknown conversation

    @Test
    void shouldReturn404WhenConversationNotFound()
            throws Exception {

        when(conversationService.conversationExists(
                CONVERSATION_ID
        )).thenReturn(false);

        mockMvc.perform(
                        get(BASE_URL + "/" + CONVERSATION_ID)
                )

                .andExpect(status().isNotFound());

        verify(conversationService, never())
                .getConversation(anyString());
    }

    // Test 6: Delete an existing conversation

    @Test
    void shouldDeleteConversation() throws Exception {

        when(conversationService.conversationExists(
                CONVERSATION_ID
        )).thenReturn(true);

        mockMvc.perform(
                        delete(BASE_URL + "/" + CONVERSATION_ID)
                )

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.conversationId")
                        .value(CONVERSATION_ID))

                .andExpect(jsonPath("$.message")
                        .value(
                                "Conversation deleted successfully"
                        ));

        verify(conversationService)
                .deleteConversation(CONVERSATION_ID);
    }

    // Test 7: Return 404 when deleting unknown conversation

    @Test
    void shouldReturn404WhenDeletingUnknownConversation()
            throws Exception {

        when(conversationService.conversationExists(
                CONVERSATION_ID
        )).thenReturn(false);

        mockMvc.perform(
                        delete(BASE_URL + "/" + CONVERSATION_ID)
                )

                .andExpect(status().isNotFound());

        verify(conversationService, never())
                .deleteConversation(anyString());
    }
}
