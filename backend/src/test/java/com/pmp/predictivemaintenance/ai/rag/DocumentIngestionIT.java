package com.pmp.predictivemaintenance.ai.rag;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
public class DocumentIngestionIT {

    @Autowired
    private DocumentIngestionService ingestionService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Verify end-to-end embedding generation with gemini-embedding-001 (768 dimensions) and idempotency")
    void testSampleDocumentsIngestionEndToEnd() {
        // 1. Ingest sample documents
        int chunksIngested = ingestionService.ingestSampleDocuments();
        assertThat(chunksIngested).isGreaterThan(0);

        // 2. Query PostgreSQL vector_store table to verify records and vector dimensions
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT count(*) AS total_count, vector_dims(embedding) AS dims FROM vector_store GROUP BY vector_dims(embedding)"
        );

        assertThat(rows).isNotEmpty();
        long totalCount = ((Number) rows.get(0).get("total_count")).longValue();
        int dims = ((Number) rows.get(0).get("dims")).intValue();

        assertThat(totalCount).isEqualTo(chunksIngested);
        assertThat(dims).isEqualTo(768);

        // 3. Test idempotency: re-ingesting should update in-place without creating duplicate rows
        int secondIngestCount = ingestionService.ingestSampleDocuments();
        assertThat(secondIngestCount).isEqualTo(chunksIngested);

        Long countAfterReingest = jdbcTemplate.queryForObject("SELECT count(*) FROM vector_store", Long.class);
        assertThat(countAfterReingest).isEqualTo(totalCount);
    }
}
