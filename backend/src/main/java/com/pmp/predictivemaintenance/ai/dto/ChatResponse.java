
package com.pmp.predictivemaintenance.ai.dto;

import java.time.Instant;

/**
 * Represents a structured AI copilot response.
 */
public record ChatResponse(

        String conversationId,

        String answer,

        Instant timestamp

) {
}
