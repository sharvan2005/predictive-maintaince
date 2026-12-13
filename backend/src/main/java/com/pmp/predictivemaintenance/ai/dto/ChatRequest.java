
package com.pmp.predictivemaintenance.ai.dto;

/**
 * Represents an incoming AI copilot chat request.
 */
public record ChatRequest(

        String conversationId,

        String message

) {
}
