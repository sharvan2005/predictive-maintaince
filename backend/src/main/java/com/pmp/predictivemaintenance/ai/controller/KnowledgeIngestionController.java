
package com.pmp.predictivemaintenance.ai.controller;

import com.pmp.predictivemaintenance.ai.dto.KnowledgeSearchResponse;
import com.pmp.predictivemaintenance.ai.rag.DocumentIngestionService;
import com.pmp.predictivemaintenance.ai.rag.DocumentRetrievalService;

import org.springframework.ai.document.Document;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.pmp.predictivemaintenance.ai.rag.RagService;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/ai/knowledge")
public class KnowledgeIngestionController {

    private final DocumentIngestionService ingestionService;
    private final DocumentRetrievalService retrievalService;
    private final RagService ragService;
    public KnowledgeIngestionController(
            DocumentIngestionService ingestionService,
            DocumentRetrievalService retrievalService,RagService ragService) {

        this.ingestionService = ingestionService;
        this.retrievalService = retrievalService;
        this.ragService = ragService;
    }

    // Store maintenance documents in pgvector
    @PostMapping("/ingest")
    public ResponseEntity<Map<String, Object>> ingestDocuments() {

        int chunksIngested =
                ingestionService.ingestSampleDocuments();

        return ResponseEntity.ok(
                Map.of(
                        "message", "Maintenance documents ingested successfully",
                        "chunksIngested", chunksIngested
                )
        );
    }

    // Retrieve relevant maintenance documents
    @GetMapping("/search")
    public ResponseEntity<KnowledgeSearchResponse> searchDocuments(
            @RequestParam("query") String query) {

        List<Document> documents =
                retrievalService.retrieveRelevantDocuments(query);

        List<KnowledgeSearchResponse.SearchResult> results =
                documents.stream()
                        .map(document ->
                                new KnowledgeSearchResponse.SearchResult(
                                        document.getText(),
                                        document.getMetadata()
                                )
                        )
                        .toList();

        return ResponseEntity.ok(
                new KnowledgeSearchResponse(
                        query,
                        results.size(),
                        results
                )
        );

    }
    @GetMapping("/ask")
    public ResponseEntity<Map<String, String>> askKnowledge(
            @RequestParam("question") String question) {

        String answer = ragService.answerQuestion(question);

        return ResponseEntity.ok(
                Map.of(
                        "question", question,
                        "answer", answer
                )
        );
    }
}
