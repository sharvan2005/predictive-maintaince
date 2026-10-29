package com.pmp.predictivemaintenance.ai.service;

import com.pmp.predictivemaintenance.ai.tools.MachineHealthTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

/**
 * Delegates chat requests to the configured Gemini model via Spring AI.
 *
 * <p>Exception strategy: each distinct failure category is re-thrown as a specific
 * {@link RuntimeException} subclass so that {@link com.pmp.predictivemaintenance.ai.controller.AiController}
 * can map them to appropriate HTTP status codes. The original exception is always
 * preserved as the cause so the full diagnostic chain is visible in logs.
 *
 * <p>The Gemini API key is never logged.
 */
@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);

    private final ChatClient chatClient;
    private final MachineHealthTool machineHealthTool;

    public AiService(
            ChatClient.Builder chatClientBuilder,
            MachineHealthTool machineHealthTool) {
        this.chatClient = chatClientBuilder.build();
        this.machineHealthTool = machineHealthTool;
    }

    /**
     * Sends {@code message} to Gemini and returns the model's text response.
     *
     * @throws GeminiAuthException      when the API key is missing, invalid, or revoked (HTTP 400/401 from Google)
     * @throws GeminiModelException     when the configured model is not available (HTTP 404 from Google)
     * @throws GeminiQuotaException     when the quota or rate limit is exceeded (HTTP 429 from Google)
     * @throws GeminiCommunicationException for any other communication failure
     */
    public String chat(String message) {
        try {
            String response = chatClient
                    .prompt()
                    .system("""
                            You are an industrial predictive maintenance assistant.
                            
                            When answering questions about a specific machine (e.g. its health, condition, status, predictions, or sensor readings), use the getMachineHealth tool to retrieve machine data.
                            
                            Present available information clearly, including:
                            - Machine code and operational status
                            - Health score (0-100 scale)
                            - Risk level (e.g., HEALTHY, LOW, MEDIUM, HIGH, CRITICAL)
                            - Failure probability
                            - Confidence
                            - Fault type
                            - Model version
                            - Prediction timestamp
                            - Sensor telemetry (vibration, temperature, current, water flow), if available
                            
                            If a machine is not found in the database, or if prediction records or sensor telemetry are unavailable, state so clearly.
                            Never invent machine data or fill in unavailable metrics with fabricated values.
                            """)
                    .user(message)
                    .tools(machineHealthTool)
                    .call()
                    .content();

            log.debug("Gemini chat completed successfully");
            return response;

        } catch (Exception e) {
            String exceptionType = e.getClass().getSimpleName();
            String msg = e.getMessage() != null ? e.getMessage() : "(no message)";

            // Classify the failure based on signals in the exception message.
            // We intentionally avoid logging the full message if it might contain
            // auth tokens, but the HTTP status code and class name are safe to log.
            if (isAuthError(msg)) {
                log.error(
                        "Gemini authentication failure [type={}]: the API key set in GEMINI_API_KEY "
                                + "was rejected by Google (400/401). Revoke the exposed key and generate a "
                                + "fresh one in Google AI Studio. Do NOT hardcode the key in source files.",
                        exceptionType, e);
                throw new GeminiAuthException(
                        "The Gemini API key is invalid or has been revoked. "
                                + "Please generate a new key in Google AI Studio.", e);
            }

            if (isModelNotFound(msg)) {
                log.error(
                        "Gemini model not found [type={}] msg=\"{}\": check spring.ai.google.genai.chat.options.model",
                        exceptionType, sanitise(msg), e);
                throw new GeminiModelException(
                        "The configured Gemini model is not available. "
                                + "Check spring.ai.google.genai.chat.options.model in application.yml.", e);
            }

            if (isQuotaError(msg)) {
                log.warn(
                        "Gemini quota or rate-limit exceeded [type={}] msg=\"{}\"",
                        exceptionType, sanitise(msg), e);
                throw new GeminiQuotaException(
                        "Gemini API quota or rate limit exceeded. Please retry later.", e);
            }

            // Generic communication failure — log the full chain for diagnostics.
            log.error(
                    "Gemini communication failure [type={}] msg=\"{}\"",
                    exceptionType, sanitise(msg), e);
            throw new GeminiCommunicationException(
                    "Communication with the Gemini API failed. See server logs for details.", e);
        }
    }

    // -------------------------------------------------------------------------
    // Exception classification helpers
    // -------------------------------------------------------------------------

    private static boolean isAuthError(String msg) {
        return msg.contains("400")
                || msg.contains("401")
                || msg.contains("API key not valid")
                || msg.contains("API_KEY_INVALID")
                || msg.contains("INVALID_ARGUMENT");
    }

    private static boolean isModelNotFound(String msg) {
        return msg.contains("404")
                || msg.contains("not found")
                || msg.contains("MODEL_NOT_FOUND");
    }

    private static boolean isQuotaError(String msg) {
        return msg.contains("429")
                || msg.toLowerCase().contains("quota")
                || msg.toLowerCase().contains("rate limit");
    }

    /**
     * Strips anything that looks like an API key (long alphanumeric token) from a
     * message before it is logged. This is a defence-in-depth measure; the key
     * should never appear in exception messages, but we sanitise just in case.
     */
    private static String sanitise(String msg) {
        if (msg == null) return "(null)";
        // Replace sequences that look like API keys (30+ alphanum/dash/underscore/dot chars)
        return msg.replaceAll("[A-Za-z0-9_\\-\\.]{30,}", "[REDACTED]");
    }

    // -------------------------------------------------------------------------
    // Typed exceptions (package-visible so AiController can catch them)
    // -------------------------------------------------------------------------

    public static class GeminiAuthException extends RuntimeException {
        public GeminiAuthException(String message, Throwable cause) { super(message, cause); }
    }

    public static class GeminiModelException extends RuntimeException {
        public GeminiModelException(String message, Throwable cause) { super(message, cause); }
    }

    public static class GeminiQuotaException extends RuntimeException {
        public GeminiQuotaException(String message, Throwable cause) { super(message, cause); }
    }

    public static class GeminiCommunicationException extends RuntimeException {
        public GeminiCommunicationException(String message, Throwable cause) { super(message, cause); }
    }
}