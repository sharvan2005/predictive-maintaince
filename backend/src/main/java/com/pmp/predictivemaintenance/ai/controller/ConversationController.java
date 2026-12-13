
package com.pmp.predictivemaintenance.ai.controller;

import com.pmp.predictivemaintenance.ai.dto.ConversationResponse;
import com.pmp.predictivemaintenance.ai.service.ConversationService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * REST APIs for managing AI conversations.
 *
 * Intended for local development until authentication
 * and conversation ownership are enforced.
 */
@RestController
@RequestMapping("/api/v1/ai/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(
            ConversationService conversationService) {

        this.conversationService = conversationService;
    }

    /**
     * Generates a new conversation ID.
     */
    @PostMapping
    public ResponseEntity<Map<String, String>>
    createConversation() {

        String conversationId =
                conversationService.createConversation();

        return ResponseEntity.ok(
                Map.of(
                        "conversationId", conversationId,
                        "message", "Conversation ID generated successfully"
                )
        );
    }

    /**
     * Retrieves all stored conversation IDs.
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>>
    getAllConversations() {

        List<String> conversationIds =
                conversationService.getAllConversationIds();

        return ResponseEntity.ok(
                Map.of(
                        "conversationCount", conversationIds.size(),
                        "conversationIds", conversationIds
                )
        );
    }

    /**
     * Retrieves the retained messages of a conversation.
     */
    @GetMapping("/{conversationId}")
    public ResponseEntity<ConversationResponse>
    getConversation(
            @PathVariable("conversationId")
            String conversationId) {

        if (!conversationService.conversationExists(
                conversationId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Conversation not found."
            );
        }

        return ResponseEntity.ok(
                conversationService.getConversation(
                        conversationId
                )
        );
    }

    /**
     * Clears the retained messages of a conversation.
     */
    @DeleteMapping("/{conversationId}")
    public ResponseEntity<Map<String, String>>
    deleteConversation(
            @PathVariable("conversationId")
            String conversationId) {

        if (!conversationService.conversationExists(
                conversationId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Conversation not found."
            );
        }

        conversationService.deleteConversation(
                conversationId
        );

        return ResponseEntity.ok(
                Map.of(
                        "conversationId", conversationId,
                        "message", "Conversation deleted successfully"
                )
        );
    }
}
