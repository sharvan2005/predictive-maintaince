
package com.pmp.predictivemaintenance.ai.service;

import com.pmp.predictivemaintenance.ai.dto.ConversationResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConversationServiceTest {

    @Mock
    private ChatMemory chatMemory;

    @Mock
    private JdbcChatMemoryRepository chatMemoryRepository;

    private ConversationService conversationService;

    private static final String CONVERSATION_ID =
            "test-conversation-001";

    @BeforeEach
    void setUp() {

        conversationService = new ConversationService(
                chatMemory,
                chatMemoryRepository
        );
    }

    // Test 1: Generate a valid conversation ID

    @Test
    void shouldCreateValidConversationId() {

        String conversationId =
                conversationService.createConversation();

        assertThat(conversationId).isNotBlank();

        assertThat(
                UUID.fromString(conversationId).toString()
        ).isEqualTo(conversationId);
    }

    // Test 2: Generate unique conversation IDs

    @Test
    void shouldCreateUniqueConversationIds() {

        String firstId =
                conversationService.createConversation();

        String secondId =
                conversationService.createConversation();

        assertThat(firstId).isNotEqualTo(secondId);
    }

    // Test 3: Retrieve all conversation IDs

    @Test
    void shouldReturnAllConversationIds() {

        when(chatMemoryRepository.findConversationIds())
                .thenReturn(List.of(
                        "conversation-001",
                        "conversation-002"
                ));

        List<String> result =
                conversationService.getAllConversationIds();

        assertThat(result).containsExactly(
                "conversation-001",
                "conversation-002"
        );

        verify(chatMemoryRepository).findConversationIds();
    }

    // Test 4: Return empty list when no conversations exist

    @Test
    void shouldReturnEmptyConversationList() {

        when(chatMemoryRepository.findConversationIds())
                .thenReturn(List.of());

        List<String> result =
                conversationService.getAllConversationIds();

        assertThat(result).isEmpty();
    }

    // Test 5: Retrieve conversation messages

    @Test
    void shouldRetrieveConversationMessages() {

        when(chatMemory.get(CONVERSATION_ID))
                .thenReturn(List.of(
                        new UserMessage(
                                "What is the health of M001?"
                        ),
                        new AssistantMessage(
                                "Machine M001 is healthy."
                        )
                ));

        ConversationResponse response =
                conversationService.getConversation(
                        CONVERSATION_ID
                );

        assertThat(response.conversationId())
                .isEqualTo(CONVERSATION_ID);

        assertThat(response.messageCount())
                .isEqualTo(2);

        assertThat(response.messages())
                .hasSize(2);

        assertThat(response.messages().get(0).role())
                .isEqualTo("USER");

        assertThat(response.messages().get(0).content())
                .isEqualTo("What is the health of M001?");

        assertThat(response.messages().get(1).role())
                .isEqualTo("ASSISTANT");

        assertThat(response.messages().get(1).content())
                .isEqualTo("Machine M001 is healthy.");

        verify(chatMemory).get(CONVERSATION_ID);
    }

    // Test 6: Retrieve an empty conversation

    @Test
    void shouldReturnEmptyConversationMessages() {

        when(chatMemory.get(CONVERSATION_ID))
                .thenReturn(List.of());

        ConversationResponse response =
                conversationService.getConversation(
                        CONVERSATION_ID
                );

        assertThat(response.messageCount()).isZero();

        assertThat(response.messages()).isEmpty();
    }

    // Test 7: Check existing conversation

    @Test
    void shouldReturnTrueWhenConversationExists() {

        when(chatMemory.get(CONVERSATION_ID))
                .thenReturn(List.of(
                        new UserMessage("Hello")
                ));

        boolean exists =
                conversationService.conversationExists(
                        CONVERSATION_ID
                );

        assertThat(exists).isTrue();
    }

    // Test 8: Check missing conversation

    @Test
    void shouldReturnFalseWhenConversationDoesNotExist() {

        when(chatMemory.get(CONVERSATION_ID))
                .thenReturn(List.of());

        boolean exists =
                conversationService.conversationExists(
                        CONVERSATION_ID
                );

        assertThat(exists).isFalse();
    }

    // Test 9: Delete conversation

    @Test
    void shouldDeleteConversation() {

        conversationService.deleteConversation(
                CONVERSATION_ID
        );

        verify(chatMemory).clear(CONVERSATION_ID);
    }

    // Test 10: Reject null conversation ID

    @Test
    void shouldRejectNullConversationId() {

        assertThatThrownBy(() ->
                conversationService.getConversation(null)
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Conversation ID cannot be empty.");

        verifyNoInteractions(chatMemory);
    }

    // Test 11: Reject blank conversation ID

    @Test
    void shouldRejectBlankConversationId() {

        assertThatThrownBy(() ->
                conversationService.getConversation("   ")
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Conversation ID cannot be empty.");

        verifyNoInteractions(chatMemory);
    }

    // Test 12: Reject invalid ID during deletion

    @Test
    void shouldRejectInvalidConversationIdDuringDeletion() {

        assertThatThrownBy(() ->
                conversationService.deleteConversation("")
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Conversation ID cannot be empty.");

        verifyNoInteractions(chatMemory);
    }

    // Test 13: Filter out internal SYSTEM and TOOL messages

    @Test
    void shouldFilterOutSystemAndToolMessages() {

        when(chatMemory.get(CONVERSATION_ID))
                .thenReturn(List.of(
                        new SystemMessage("System prompt"),
                        new UserMessage("Analyze M001"),
                        ToolResponseMessage.builder().responses(List.of()).build(),
                        new AssistantMessage("M001 is healthy.")
                ));

        ConversationResponse response =
                conversationService.getConversation(CONVERSATION_ID);

        assertThat(response.messageCount()).isEqualTo(2);
        assertThat(response.messages()).hasSize(2);
        assertThat(response.messages().get(0).role()).isEqualTo("USER");
        assertThat(response.messages().get(1).role()).isEqualTo("ASSISTANT");
    }

    // Test 14: Reject invalid ID during existence check

    @Test
    void shouldRejectInvalidConversationIdDuringExistenceCheck() {

        assertThatThrownBy(() ->
                conversationService.conversationExists("")
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Conversation ID cannot be empty.");

        verifyNoInteractions(chatMemory);
    }
}
