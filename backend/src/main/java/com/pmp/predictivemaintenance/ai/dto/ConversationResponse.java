
package com.pmp.predictivemaintenance.ai.dto;

import java.util.List;

/**
 * Represents the retained messages of an AI conversation.
 */
public record ConversationResponse(
        String conversationId,
        int messageCount,
        List<ConversationMessage> messages
) {
}
