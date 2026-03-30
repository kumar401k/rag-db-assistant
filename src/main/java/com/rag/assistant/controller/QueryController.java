package com.rag.assistant.controller;

import com.rag.assistant.model.QueryRequest;
import com.rag.assistant.model.QueryResponse;
import com.rag.assistant.service.RagQueryService;
import com.rag.assistant.service.SchemaContextService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * QueryController
 *
 * REST API surface for the RAG Database Assistant.
 *
 * POST /api/query       — main endpoint: English → SQL → ResultSet
 * GET  /api/schema      — returns the DB schema context used by RAG
 * GET  /api/health      — health check
 * GET  /api/examples    — returns sample queries to try
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class QueryController {

    private final RagQueryService ragQueryService;
    private final SchemaContextService schemaContextService;

    /**
     * Main RAG endpoint.
     * Send a natural-language question, get back SQL + result rows.
     *
     * Example body:
     * {
     *   "query": "Show me the top 5 customers by total order value",
     *   "maxRows": 10
     * }
     */
    @PostMapping("/query")
    public ResponseEntity<QueryResponse> query(@Valid @RequestBody QueryRequest request) {
        log.info("Received query: {}", request.getQuery());
        QueryResponse response = ragQueryService.process(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Returns the full schema context that is injected into Claude's system prompt.
     * Useful for debugging what the RAG layer "knows" about your database.
     */
    @GetMapping("/schema")
    public ResponseEntity<Map<String, String>> getSchema() {
        return ResponseEntity.ok(Map.of(
                "schemaContext", schemaContextService.getSchemaContext()
        ));
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "status",  "UP",
                "service", "RAG DB Assistant",
                "version", "1.0.0"
        ));
    }

    /**
     * Returns sample English queries the user can try.
     */
    @GetMapping("/examples")
    public ResponseEntity<Map<String, Object>> examples() {
        return ResponseEntity.ok(Map.of(
            "description", "Sample queries you can POST to /api/query",
            "examples", new String[]{
                "Show me all customers from the USA",
                "What are the top 5 best-selling products by quantity?",
                "List all orders that are currently being processed",
                "Which customer has spent the most money in total?",
                "Show me all electronics products under $200",
                "How many orders were placed each month in 2024?",
                "What is the average order value by country?",
                "List products that are low on stock (less than 50 units)",
                "Show me all orders placed by Alice Johnson",
                "Which categories have the most products?"
            }
        ));
    }

    /**
     * Invalidates the schema cache — useful after schema changes.
     */
    @PostMapping("/schema/refresh")
    public ResponseEntity<Map<String, String>> refreshSchema() {
        schemaContextService.invalidateCache();
        return ResponseEntity.ok(Map.of("status", "Schema cache invalidated"));
    }
}
