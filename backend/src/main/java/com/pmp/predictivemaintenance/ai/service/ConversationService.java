
package com.pmp.predictivemaintenance.ai.service;

import com.pmp.predictivemaintenance.ai.dto.ConversationMessage;
import com.pmp.predictivemaintenance.ai.dto.ConversationResponse;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Manages persistent AI conversations.
 */
@Service
public class ConversationService {

    private final ChatMemory chatMemory;

    private final JdbcChatMemoryRepository chatMemoryRepository;

    public ConversationService(
            ChatMemory chatMemory,
            JdbcChatMemoryRepository chatMemoryRepository) {

        this.chatMemory = chatMemory;

        this.chatMemoryRepository = chatMemoryRepository;
    }

    /**
     * Generates a unique conversation identifier.
     */
    public String createConversation() {

        return UUID.randomUUID().toString();
    }

    /**
     * Retrieves all conversation IDs stored in PostgreSQL.
     */
    public List<String> getAllConversationIds() {

        return chatMemoryRepository.findConversationIds();
    }

    /**
     * Retrieves the retained messages of a conversation.
     */
    public ConversationResponse getConversation(
            String conversationId) {

        validateConversationId(conversationId);

        List<ConversationMessage> messages =
                chatMemory.get(conversationId)
                        .stream()
                        .filter(message ->
                                message.getMessageType() == MessageType.USER
                                        || message.getMessageType() == MessageType.ASSISTANT
                        )
                        .map(message -> new ConversationMessage(
                                message.getMessageType().name(),
                                message.getText()
                        ))
                        .toList();

        return new ConversationResponse(
                conversationId,
                messages.size(),
                messages
        );
    }

    /**
     * Checks whether a conversation has stored messages.
     */
    public boolean conversationExists(
            String conversationId) {

        validateConversationId(conversationId);

        return !chatMemory.get(conversationId).isEmpty();
    }

    /**
     * Clears all retained messages for a conversation.
     */
    public void deleteConversation(
            String conversationId) {

        validateConversationId(conversationId);

        chatMemory.clear(conversationId);
    }

    /**
     * Validates conversation identifiers.
     */
    private void validateConversationId(
            String conversationId) {

        if (conversationId == null
                || conversationId.isBlank()) {

            throw new IllegalArgumentException(
                    "Conversation ID cannot be empty."
            );
        }
    }
}
