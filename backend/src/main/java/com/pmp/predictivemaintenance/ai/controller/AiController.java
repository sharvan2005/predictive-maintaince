package com.pmp.predictivemaintenance.ai.controller;

import com.pmp.predictivemaintenance.ai.dto.MachineHealth;
import com.pmp.predictivemaintenance.ai.service.AiService;
import com.pmp.predictivemaintenance.ai.tools.MachineHealthTool;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller exposing the Gemini AI chat endpoint.
 *
 * <p>HTTP status mapping:
 * <ul>
 *   <li>200 OK   – successful Gemini response
 *   <li>401 Unauthorized – API key rejected by Google
 *   <li>502 Bad Gateway  – model not found or general communication failure
 *   <li>429 Too Many Requests – quota / rate-limit exceeded
 * </ul>
 *
 * Stack traces and credentials are never returned to clients; only a safe,
 * human-readable {@link ProblemDetail} body is sent.
 */
@RestController
@RequestMapping("/api/v1/ai")
public class AiController {

    private final AiService aiService;
    private final MachineHealthTool machineHealthTool;

    public AiController(
            AiService aiService,
            MachineHealthTool machineHealthTool) {
        this.aiService = aiService;
        this.machineHealthTool = machineHealthTool;
    }

    @GetMapping("/health/{machineCode}")
    public MachineHealth getHealth(@PathVariable String machineCode) {
        return machineHealthTool.getMachineHealth(machineCode);
    }

    /**
     * Sends a natural-language message to Gemini and streams the text response.
     *
     * @param message the user's question or instruction
     * @return the Gemini response as plain text (200 OK)
     */
    @GetMapping("/chat")
    public String chat(@RequestParam String message) {
        return aiService.chat(message);
    }

    // -------------------------------------------------------------------------
    // Exception → HTTP status mappings
    // -------------------------------------------------------------------------

    @ExceptionHandler(AiService.GeminiAuthException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ProblemDetail handleAuthError(AiService.GeminiAuthException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        detail.setTitle("Gemini Authentication Failure");
        return detail;
    }

    @ExceptionHandler(AiService.GeminiModelException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public ProblemDetail handleModelError(AiService.GeminiModelException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, ex.getMessage());
        detail.setTitle("Gemini Model Unavailable");
        return detail;
    }

    @ExceptionHandler(AiService.GeminiQuotaException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public ProblemDetail handleQuotaError(AiService.GeminiQuotaException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        detail.setTitle("Gemini Quota Exceeded");
        return detail;
    }

    @ExceptionHandler(AiService.GeminiCommunicationException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public ProblemDetail handleCommunicationError(AiService.GeminiCommunicationException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, ex.getMessage());
        detail.setTitle("Gemini Communication Failure");
        return detail;
    }
}
