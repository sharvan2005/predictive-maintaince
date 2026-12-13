
package com.pmp.predictivemaintenance.ai.dto;

import java.util.List;
import java.util.Map;

public record KnowledgeSearchResponse(
        String query,
        int resultCount,
        List<SearchResult> results
) {
    public record SearchResult(
            String content,
            Map<String, Object> metadata
    ) {}
}
