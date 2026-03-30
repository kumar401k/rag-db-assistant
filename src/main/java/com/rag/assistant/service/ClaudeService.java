package com.rag.assistant.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.assistant.config.AnthropicConfig;
import com.rag.assistant.model.AnthropicRequest;
import com.rag.assistant.model.AnthropicResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;

/**
 * ClaudeService
 *
 * Calls the Anthropic Claude API with:
 *   - System prompt containing the full DB schema (the RAG context)
 *   - User message containing the English question
 *
 * Returns a structured response containing the generated SQL and explanation.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ClaudeService {

    private final RestTemplate restTemplate;
    private final AnthropicConfig config;
    private final SchemaContextService schemaContextService;
    private final ObjectMapper objectMapper;

    /**
     * Given an English question, returns Claude's response containing
     * the generated SQL and a plain-English explanation.
     *
     * @param userQuestion  the natural language query from the user
     * @return raw text from Claude (contains SQL + explanation)
     */
    public String generateSqlFromQuestion(String userQuestion) {
        String schemaContext = schemaContextService.getSchemaContext();
        String systemPrompt  = buildSystemPrompt(schemaContext);

        AnthropicRequest request = AnthropicRequest.builder()
                .model(config.getModel())
                .maxTokens(config.getMaxTokens())
                .system(systemPrompt)
                .messages(List.of(
                        AnthropicRequest.Message.builder()
                                .role("user")
                                .content(userQuestion)
                                .build()
                ))
                .build();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-api-key", config.getKey());
        headers.set("anthropic-version", "2023-06-01");

        HttpEntity<AnthropicRequest> entity = new HttpEntity<>(request, headers);

        log.debug("Calling Claude API with model={}", config.getModel());

        ResponseEntity<AnthropicResponse> response = restTemplate.exchange(
                config.getUrl(),
                HttpMethod.POST,
                entity,
                AnthropicResponse.class
        );

        if (response.getBody() == null) {
            throw new RuntimeException("Empty response from Claude API");
        }

        String text = response.getBody().getTextContent();
        log.debug("Claude response received ({} chars)", text.length());
        return text;
    }

    // ─── System Prompt Builder ────────────────────────────────────────────────

    private String buildSystemPrompt(String schemaContext) {
        return """
                You are an expert SQL assistant for an e-commerce database.
                Your job is to convert a user's English question into a valid SQL SELECT query
                and explain what the query does.

                """ + schemaContext + """

                STRICT RULES:
                1. Generate ONLY SELECT queries. Never INSERT, UPDATE, DELETE, DROP, or DDL.
                2. Use only tables and columns that exist in the schema above.
                3. Always use table aliases for clarity (e.g. c for customers, o for orders).
                4. Limit results to 50 rows unless the user explicitly asks for more.
                5. For aggregations, always include GROUP BY correctly.
                6. Use proper JOINs (never implicit cross joins).
                7. H2 SQL syntax: use standard SQL; LIMIT works for row limiting.

                OUTPUT FORMAT (strictly follow this):
                Return your answer in this exact format with these exact markers:

                SQL:
                ```sql
                <your SQL query here>
                ```

                EXPLANATION:
                <one or two sentence plain English explanation of what this query retrieves>

                Do not include anything else. No preamble, no markdown outside the markers above.
                """;
    }
}
