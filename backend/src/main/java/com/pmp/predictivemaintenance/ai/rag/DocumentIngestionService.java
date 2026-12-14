
package com.pmp.predictivemaintenance.ai.rag;

import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DocumentIngestionService {

    private final VectorStore vectorStore;

    private final TokenTextSplitter textSplitter =
            TokenTextSplitter.builder()
                    .withChunkSize(500)
                    .withMinChunkSizeChars(100)
                    .withMinChunkLengthToEmbed(10)
                    .withMaxNumChunks(1000)
                    .withKeepSeparator(true)
                    .build();

    public DocumentIngestionService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public int ingestSampleDocuments() {

        List<Document> documents = List.of(
                loadDocument("maintenance-docs/vibration-maintenance.txt"),
                loadDocument("maintenance-docs/bearing-maintenance.txt")
        );

        // Split documents into smaller chunks.
        List<Document> chunks = textSplitter.apply(documents);

        // Assign deterministic IDs to prevent duplicate chunks.
        List<Document> identifiedChunks = new ArrayList<>();

        for (int i = 0; i < chunks.size(); i++) {

            Document chunk = chunks.get(i);

            String source = (String) chunk.getMetadata()
                    .getOrDefault("source", "doc");

            String uniqueKey = source + "#chunk_" + i;

            UUID deterministicId = UUID.nameUUIDFromBytes(
                    uniqueKey.getBytes(StandardCharsets.UTF_8)
            );

            Document identifiedDocument = new Document(
                    deterministicId.toString(),
                    chunk.getText(),
                    chunk.getMetadata()
            );

            identifiedChunks.add(identifiedDocument);
        }

        // Generate embeddings and store chunks in PostgreSQL.
        vectorStore.add(identifiedChunks);

        return identifiedChunks.size();
    }

    private Document loadDocument(String filePath) {

        ClassPathResource resource =
                new ClassPathResource(filePath);

        try (InputStream inputStream = resource.getInputStream()) {

            String content = new String(
                    inputStream.readAllBytes(),
                    StandardCharsets.UTF_8
            );

            return new Document(
                    content,
                    Map.of(
                            "source", filePath,
                            "documentType", "maintenance"
                    )
            );

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Failed to load maintenance document: " + filePath,
                    exception
            );
        }
    }
}
