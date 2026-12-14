
package com.pmp.predictivemaintenance.ai.tools;

import com.pmp.predictivemaintenance.ai.rag.DocumentRetrievalService;

import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class MaintenanceKnowledgeTool {

    private final DocumentRetrievalService retrievalService;

    public MaintenanceKnowledgeTool(
            DocumentRetrievalService retrievalService) {

        this.retrievalService = retrievalService;
    }

    @Tool(description = """
            Search the industrial maintenance knowledge base
            for relevant technical information.

            Use this tool when the user asks about machine faults,
            abnormal vibration, bearing damage, maintenance
            procedures, possible fault causes, inspection steps,
            or maintenance safety precautions.

            This tool provides general maintenance knowledge,
            not actual machine sensor readings.
            """)
    public String searchMaintenanceKnowledge(

            @ToolParam(description = """
                    A descriptive maintenance-related search query,
                    including the relevant symptoms or fault type.
                    """)
            String query) {

        if (query == null || query.isBlank()) {
            return "Maintenance search query cannot be empty.";
        }

        List<Document> documents =
                retrievalService.retrieveRelevantDocuments(query);

        if (documents.isEmpty()) {
            return "No relevant maintenance knowledge was found.";
        }

        return documents.stream()
                .map(document ->
                        "Source: "
                                + document.getMetadata()
                                .getOrDefault("source", "Unknown")
                                + "\n"
                                + document.getText()
                )
                .collect(Collectors.joining("\n\n"));
    }
}
