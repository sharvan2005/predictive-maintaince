
package com.pmp.predictivemaintenance.ai.controller;

import com.pmp.predictivemaintenance.ai.dto.ChatRequest;
import com.pmp.predictivemaintenance.ai.dto.ChatResponse;
import com.pmp.predictivemaintenance.ai.dto.MachineHealth;
import com.pmp.predictivemaintenance.ai.service.AiService;
import com.pmp.predictivemaintenance.ai.tools.MachineHealthTool;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

/**
 * REST controller exposing the Gemini AI copilot endpoints.
 *
 * Supports:
 * - Machine health retrieval
 * - AI chatbot
 * - RAG-based maintenance recommendations
 * - Persistent conversation memory
 * - Structured JSON chat requests and responses
 *
 * HTTP status mapping:
 * - 200 OK: Successful response
 * - 400 Bad Request: Invalid request parameters
 * - 401 Unauthorized: Gemini API key rejected
 * - 429 Too Many Requests: Gemini quota exceeded
 * - 502 Bad Gateway: Gemini communication or model failure
 *
 * Stack traces and credentials are never intentionally
 * returned to clients.
 */
@RestController
@RequestMapping("/api/v1/ai")
public class AiController {

    private static final int MAX_CONVERSATION_ID_LENGTH = 36;

    private static final int MAX_MESSAGE_LENGTH = 10000;

    private final AiService aiService;

    private final MachineHealthTool machineHealthTool;

    public AiController(
            AiService aiService,
            MachineHealthTool machineHealthTool) {

        this.aiService = aiService;

        this.machineHealthTool = machineHealthTool;
    }

    // ---------------------------------------------------------
    // Machine health endpoint
    // ---------------------------------------------------------

    /**
     * Retrieves the latest available machine health information.
     */
    @GetMapping("/health/{machineCode}")
    public MachineHealth getHealth(
            @PathVariable("machineCode") String machineCode) {

        return machineHealthTool.getMachineHealth(machineCode);
    }

    // ---------------------------------------------------------
    // Legacy GET chat endpoint
    // ---------------------------------------------------------

    /**
     * Sends a natural-language message to Gemini while
     * maintaining conversation context.
     *
     * Retained for backward compatibility with existing clients.
     *
     * @param message User's question or instruction
     * @param conversationId Unique conversation identifier
     * @return Gemini response as plain text
     */
    @GetMapping("/chat")
    public String chat(
            @RequestParam("message") String message,
            @RequestParam("conversationId") String conversationId) {

        validateChatRequest(message, conversationId);

        return aiService.chat(
                message,
                conversationId
        );
    }

    // ---------------------------------------------------------
    // Structured POST chat endpoint
    // ---------------------------------------------------------

    /**
     * Processes a structured AI copilot chat request.
     *
     * Supports:
     * - Persistent conversation memory
     * - Machine-health tool calling
     * - RAG-based maintenance recommendations
     *
     * @param request Structured JSON chat request
     * @return Structured JSON chat response
     */
    @PostMapping("/chat")
    public ChatResponse chatPost(
            @RequestBody ChatRequest request) {

        if (request == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Request body cannot be empty."
            );
        }

        // Validate the message and conversation ID.

        validateChatRequest(
                request.message(),
                request.conversationId()
        );

        // Generate the response using the existing AI service.

        String answer = aiService.chat(
                request.message(),
                request.conversationId()
        );

        // Return the structured JSON response.

        return new ChatResponse(
                request.conversationId(),
                answer,
                Instant.now()
        );
    }

    // ---------------------------------------------------------
    // Shared chat request validation
    // ---------------------------------------------------------

    /**
     * Validates incoming chat requests.
     *
     * Used by both GET and POST chat endpoints to ensure
     * consistent validation behaviour.
     */
    private void validateChatRequest(
            String message,
            String conversationId) {

        // Validate the user message.

        if (message == null || message.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message cannot be empty."
            );
        }

        // Prevent excessively large messages.

        if (message.length() > MAX_MESSAGE_LENGTH) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message cannot exceed "
                            + MAX_MESSAGE_LENGTH
                            + " characters."
            );
        }

        // Validate the conversation identifier.

        if (conversationId == null
                || conversationId.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Conversation ID cannot be empty."
            );
        }

        // Validate the conversation ID length.

        if (conversationId.length()
                > MAX_CONVERSATION_ID_LENGTH) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Conversation ID cannot exceed "
                            + MAX_CONVERSATION_ID_LENGTH
                            + " characters."
            );
        }
    }

    // ---------------------------------------------------------
    // Exception -> HTTP status mappings
    // ---------------------------------------------------------

    /**
     * Handles Gemini authentication failures.
     */
    @ExceptionHandler(AiService.GeminiAuthException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ProblemDetail handleAuthError(
            AiService.GeminiAuthException ex) {

        ProblemDetail detail =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.UNAUTHORIZED,
                        ex.getMessage()
                );

        detail.setTitle("Gemini Authentication Failure");

        return detail;
    }

    /**
     * Handles unavailable or invalid Gemini models.
     */
    @ExceptionHandler(AiService.GeminiModelException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public ProblemDetail handleModelError(
            AiService.GeminiModelException ex) {

        ProblemDetail detail =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.BAD_GATEWAY,
                        ex.getMessage()
                );

        detail.setTitle("Gemini Model Unavailable");

        return detail;
    }

    /**
     * Handles Gemini API quota and rate-limit failures.
     */
    @ExceptionHandler(AiService.GeminiQuotaException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public ProblemDetail handleQuotaError(
            AiService.GeminiQuotaException ex) {

        ProblemDetail detail =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.TOO_MANY_REQUESTS,
                        ex.getMessage()
                );

        detail.setTitle("Gemini Quota Exceeded");

        return detail;
    }

    /**
     * Handles communication failures with Gemini.
     */
    @ExceptionHandler(
            AiService.GeminiCommunicationException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public ProblemDetail handleCommunicationError(
            AiService.GeminiCommunicationException ex) {

        ProblemDetail detail =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.BAD_GATEWAY,
                        ex.getMessage()
                );

        detail.setTitle("Gemini Communication Failure");

        return detail;
    }
}
