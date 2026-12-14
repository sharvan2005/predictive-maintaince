package com.pmp.predictivemaintenance.ai.rag;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentIngestionServiceTest {

    static class RecordingVectorStore implements VectorStore {
        final List<List<Document>> addedBatches = new ArrayList<>();

        @Override
        public void add(List<Document> documents) {
            addedBatches.add(new ArrayList<>(documents));
        }

        @Override
        public void delete(List<String> idList) {}

        @Override
        public void delete(Filter.Expression filterExpression) {}

        @Override
        public List<Document> similaritySearch(SearchRequest request) {
            return List.of();
        }
    }

    @Test
    @DisplayName("Should load sample docs, split into chunks, assign deterministic UUIDs, and add to VectorStore")
    void shouldIngestSampleDocumentsWithDeterministicIds() {
        RecordingVectorStore vectorStore = new RecordingVectorStore();
        DocumentIngestionService service = new DocumentIngestionService(vectorStore);

        int chunksIngested = service.ingestSampleDocuments();

        assertThat(chunksIngested).isGreaterThan(0);
        assertThat(vectorStore.addedBatches).hasSize(1);

        List<Document> addedChunks = vectorStore.addedBatches.get(0);
        assertThat(addedChunks).hasSize(chunksIngested);

        for (Document chunk : addedChunks) {
            assertThat(chunk.getId()).isNotBlank();
            // Verify ID is a valid RFC 4122 UUID
            UUID parsed = UUID.fromString(chunk.getId());
            assertThat(parsed).isNotNull();

            // Verify content and metadata
            assertThat(chunk.getText()).isNotBlank();
            assertThat(chunk.getMetadata()).containsKey("source");
        }

        // Test idempotency: re-running ingestion must produce the exact same IDs
        service.ingestSampleDocuments();
        assertThat(vectorStore.addedBatches).hasSize(2);
        List<Document> secondRunChunks = vectorStore.addedBatches.get(1);

        assertThat(secondRunChunks).hasSameSizeAs(addedChunks);
        for (int i = 0; i < addedChunks.size(); i++) {
            assertThat(secondRunChunks.get(i).getId()).isEqualTo(addedChunks.get(i).getId());
        }
    }
}
