
package com.pmp.predictivemaintenance.ai.config;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures persistent AI conversation memory using PostgreSQL.
 *
 * Conversation messages are stored in the existing PostgreSQL
 * database and remain available after application restarts.
 *
 * Each conversation maintains a maximum window of 20 messages.
 */
@Configuration
public class ChatMemoryConfig {

    @Bean
    public ChatMemory chatMemory(
            JdbcChatMemoryRepository chatMemoryRepository) {

        return MessageWindowChatMemory.builder()

                // Store conversation messages in PostgreSQL.
                .chatMemoryRepository(chatMemoryRepository)

                // Retain a maximum of 20 messages per conversation.
                .maxMessages(20)

                .build();
    }
}
