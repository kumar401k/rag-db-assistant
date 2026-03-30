package com.rag.assistant.service;

import com.rag.assistant.model.QueryRequest;
import com.rag.assistant.model.QueryResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * RagQueryService  — the RAG Orchestrator
 *
 * Pipeline for each user query:
 *
 *   1. RETRIEVE  — SchemaContextService introspects the live DB and builds
 *                  a rich schema description (tables, columns, FKs, samples).
 *
 *   2. AUGMENT   — ClaudeService injects that schema context into the Claude
 *                  system prompt alongside the user's English question.
 *
 *   3. GENERATE  — Claude returns a SQL query + plain-English explanation.
 *
 *   4. EXECUTE   — SqlExecutionService runs the SQL safely against H2 and
 *                  returns the result set.
 *
 *   5. RESPOND   — QueryResponse is assembled and returned to the controller.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RagQueryService {

    private final ClaudeService claudeService;
    private final SqlExecutionService sqlExecutionService;

    // Matches ```sql ... ``` block
    private static final Pattern SQL_PATTERN =
            Pattern.compile("```sql\\s*([\\s\\S]*?)```", Pattern.CASE_INSENSITIVE);

    // Matches EXPLANATION: ... (to end of string)
    private static final Pattern EXPLANATION_PATTERN =
            Pattern.compile("EXPLANATION:\\s*([\\s\\S]+)", Pattern.CASE_INSENSITIVE);

    /**
     * Full RAG pipeline: English question → SQL → ResultSet → QueryResponse
     */
    public QueryResponse process(QueryRequest request) {
        String userQuery = request.getQuery().trim();
        log.info("Processing RAG query: {}", userQuery);

        try {
            // Step 1 & 2: Retrieve schema context + Augment Claude prompt
            String claudeResponse = claudeService.generateSqlFromQuestion(userQuery);
            log.debug("Claude raw response:\n{}", claudeResponse);

            // Step 3: Parse SQL and explanation out of Claude's response
            String sql = extractSql(claudeResponse);
            String explanation = extractExplanation(claudeResponse);

            log.info("Generated SQL: {}", sql);

            // Step 4: Execute SQL against H2
            SqlExecutionService.ExecutionResult result =
                    sqlExecutionService.execute(sql, request.getMaxRows());

            // Step 5: Build and return response
            return QueryResponse.builder()
                    .originalQuery(userQuery)
                    .generatedSql(sql)
                    .explanation(explanation)
                    .columns(result.columns())
                    .rows(result.rows())
                    .rowCount(result.rows().size())
                    .executionTimeMs(result.executionTimeMs())
                    .build();

        } catch (SqlExecutionService.SqlExecutionException e) {
            log.error("SQL execution failed for query: {}", userQuery, e);
            return QueryResponse.builder()
                    .originalQuery(userQuery)
                    .error("The generated SQL could not be executed: " + e.getMessage())
                    .suggestion("Try rephrasing your question or check that you're asking about existing data.")
                    .build();

        } catch (SecurityException e) {
            log.warn("Security violation for query: {}", userQuery, e);
            return QueryResponse.builder()
                    .originalQuery(userQuery)
                    .error("Query blocked for security: " + e.getMessage())
                    .suggestion("Only data retrieval (SELECT) queries are allowed.")
                    .build();

        } catch (Exception e) {
            log.error("Unexpected error processing query: {}", userQuery, e);
            return QueryResponse.builder()
                    .originalQuery(userQuery)
                    .error("An unexpected error occurred: " + e.getMessage())
                    .suggestion("Please check your API key configuration and try again.")
                    .build();
        }
    }

    // Parsing helpers
    private String extractSql(String claudeResponse) {
        Matcher m = SQL_PATTERN.matcher(claudeResponse);
        if (m.find()) {
            return m.group(1).trim();
        }
        // Fallback: look for a line starting with SELECT
        for (String line : claudeResponse.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.toUpperCase().startsWith("SELECT") ||
                trimmed.toUpperCase().startsWith("WITH")) {
                return trimmed;
            }
        }
        throw new RuntimeException(
            "Could not extract SQL from Claude response. Response was:\n" + claudeResponse
        );
    }

    private String extractExplanation(String claudeResponse) {
        Matcher m = EXPLANATION_PATTERN.matcher(claudeResponse);
        if (m.find()) {
            return m.group(1).trim();
        }
        return "No explanation provided.";
    }
}
