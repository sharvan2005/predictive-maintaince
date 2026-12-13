
package com.pmp.predictivemaintenance.ai.dto;

/**
 * Represents an individual conversation message.
 */
public record ConversationMessage(
        String role,
        String content
) {
}
