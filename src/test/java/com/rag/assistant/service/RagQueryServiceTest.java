package com.rag.assistant.service;

import com.rag.assistant.model.QueryRequest;
import com.rag.assistant.model.QueryResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for RagQueryService covering:
 *  - Full happy-path pipeline (SQL block, explanation parsed, response assembled)
 *  - SQL extraction: ```sql block, fallback SELECT line, fallback WITH line
 *  - Explanation extraction: EXPLANATION section present or absent
 *  - Exception handling: SqlExecutionException, SecurityException, generic Exception
 *  - Query trimming and metadata (rowCount, executionTimeMs, originalQuery)
 */
@ExtendWith(MockitoExtension.class)
class RagQueryServiceTest {

    @Mock private ClaudeService claudeService;
    @Mock private SqlExecutionService sqlExecutionService;

    @InjectMocks
    private RagQueryService ragQueryService;

    // ── Helper factories ───────────────────────────────────────────────────────

    private QueryRequest req(String query) {
        return new QueryRequest(query, 10);
    }

    private SqlExecutionService.ExecutionResult okResult() {
        return new SqlExecutionService.ExecutionResult(
                List.of("ID", "FIRST_NAME"),
                List.of(Map.of("ID", 1, "FIRST_NAME", "Alice")),
                50L);
    }

    // ── Happy-path: SQL block extraction ──────────────────────────────────────

    @Test
    void process_sqlCodeBlock_extractedCorrectly() {
        String claude = "```sql\nSELECT * FROM customers\n```\n\nEXPLANATION: Gets all customers.";
        when(claudeService.generateSqlFromQuestion("show customers")).thenReturn(claude);
        when(sqlExecutionService.execute("SELECT * FROM customers", 10)).thenReturn(okResult());

        QueryResponse resp = ragQueryService.process(req("show customers"));

        assertThat(resp.getGeneratedSql()).isEqualTo("SELECT * FROM customers");
        assertThat(resp.getError()).isNull();
    }

    @Test
    void process_sqlCodeBlock_caseInsensitiveSqlMarker() {
        String claude = "```SQL\nSELECT id FROM customers\n```\n\nEXPLANATION: Gets ids.";
        when(claudeService.generateSqlFromQuestion("get ids")).thenReturn(claude);
        when(sqlExecutionService.execute("SELECT id FROM customers", 10)).thenReturn(okResult());

        QueryResponse resp = ragQueryService.process(req("get ids"));

        assertThat(resp.getGeneratedSql()).isEqualTo("SELECT id FROM customers");
    }

    @Test
    void process_fallbackSelectLine_extractedFromPlainText() {
        String claude = "Here is your result:\nSELECT * FROM customers LIMIT 10\n";
        when(claudeService.generateSqlFromQuestion("show customers")).thenReturn(claude);
        when(sqlExecutionService.execute("SELECT * FROM customers LIMIT 10", 10)).thenReturn(okResult());

        QueryResponse resp = ragQueryService.process(req("show customers"));

        assertThat(resp.getGeneratedSql()).isEqualTo("SELECT * FROM customers LIMIT 10");
        assertThat(resp.getError()).isNull();
    }

    @Test
    void process_fallbackWithLine_extractedFromPlainText() {
        String claude = "Query:\nWITH cte AS (SELECT * FROM customers) SELECT * FROM cte\n";
        when(claudeService.generateSqlFromQuestion("cte query")).thenReturn(claude);
        when(sqlExecutionService.execute(
                "WITH cte AS (SELECT * FROM customers) SELECT * FROM cte", 10))
                .thenReturn(okResult());

        QueryResponse resp = ragQueryService.process(req("cte query"));

        assertThat(resp.getGeneratedSql()).startsWith("WITH cte");
    }

    // ── Explanation extraction ─────────────────────────────────────────────────

    @Test
    void process_explanationPresent_parsedCorrectly() {
        String claude = "```sql\nSELECT * FROM customers\n```\n\nEXPLANATION: Fetches all customers.";
        when(claudeService.generateSqlFromQuestion("show customers")).thenReturn(claude);
        when(sqlExecutionService.execute("SELECT * FROM customers", 10)).thenReturn(okResult());

        QueryResponse resp = ragQueryService.process(req("show customers"));

        assertThat(resp.getExplanation()).isEqualTo("Fetches all customers.");
    }

    @Test
    void process_noExplanationSection_returnsDefault() {
        String claude = "```sql\nSELECT * FROM customers\n```\n";
        when(claudeService.generateSqlFromQuestion("show customers")).thenReturn(claude);
        when(sqlExecutionService.execute("SELECT * FROM customers", 10)).thenReturn(okResult());

        QueryResponse resp = ragQueryService.process(req("show customers"));

        assertThat(resp.getExplanation()).isEqualTo("No explanation provided.");
    }

    @Test
    void process_explanationCaseInsensitive() {
        String claude = "```sql\nSELECT 1\n```\n\nexplanation: lowercase marker works.";
        when(claudeService.generateSqlFromQuestion("q")).thenReturn(claude);
        when(sqlExecutionService.execute("SELECT 1", 10)).thenReturn(okResult());

        QueryResponse resp = ragQueryService.process(req("q"));

        assertThat(resp.getExplanation()).isEqualTo("lowercase marker works.");
    }

    // ── Response metadata ──────────────────────────────────────────────────────

    @Test
    void process_rowCount_matchesResultSize() {
        String claude = "```sql\nSELECT * FROM customers\n```\n\nEXPLANATION: All.";
        when(claudeService.generateSqlFromQuestion("q")).thenReturn(claude);
        when(sqlExecutionService.execute("SELECT * FROM customers", 10)).thenReturn(okResult());

        QueryResponse resp = ragQueryService.process(req("q"));

        assertThat(resp.getRowCount()).isEqualTo(1);
    }

    @Test
    void process_executionTimeMs_passedThrough() {
        String claude = "```sql\nSELECT * FROM customers\n```\n\nEXPLANATION: All.";
        when(claudeService.generateSqlFromQuestion("q")).thenReturn(claude);
        when(sqlExecutionService.execute("SELECT * FROM customers", 10)).thenReturn(okResult());

        QueryResponse resp = ragQueryService.process(req("q"));

        assertThat(resp.getExecutionTimeMs()).isEqualTo(50L);
    }

    @Test
    void process_columns_passedThrough() {
        String claude = "```sql\nSELECT * FROM customers\n```\n\nEXPLANATION: All.";
        when(claudeService.generateSqlFromQuestion("q")).thenReturn(claude);
        when(sqlExecutionService.execute("SELECT * FROM customers", 10)).thenReturn(okResult());

        QueryResponse resp = ragQueryService.process(req("q"));

        assertThat(resp.getColumns()).containsExactly("ID", "FIRST_NAME");
    }

    @Test
    void process_originalQuery_trimmedBeforeProcessing() {
        String claude = "```sql\nSELECT * FROM customers\n```\n\nEXPLANATION: All.";
        when(claudeService.generateSqlFromQuestion("show customers")).thenReturn(claude);
        when(sqlExecutionService.execute("SELECT * FROM customers", 10)).thenReturn(okResult());

        QueryResponse resp = ragQueryService.process(new QueryRequest("  show customers  ", 10));

        assertThat(resp.getOriginalQuery()).isEqualTo("show customers");
    }

    // ── Exception handling ─────────────────────────────────────────────────────

    @Test
    void process_sqlExecutionException_returnsErrorResponse() {
        String claude = "```sql\nSELECT * FROM bad_table\n```\n\nEXPLANATION: Bad.";
        when(claudeService.generateSqlFromQuestion("bad query")).thenReturn(claude);
        when(sqlExecutionService.execute("SELECT * FROM bad_table", 10))
                .thenThrow(new SqlExecutionService.SqlExecutionException(
                        "Table not found", "SELECT * FROM bad_table"));

        QueryResponse resp = ragQueryService.process(req("bad query"));

        assertThat(resp.getError()).contains("could not be executed");
        assertThat(resp.getSuggestion()).contains("rephrasing");
        assertThat(resp.getOriginalQuery()).isEqualTo("bad query");
    }

    @Test
    void process_securityException_returnsSecurityErrorResponse() {
        String claude = "```sql\nSELECT * FROM customers\n```\n\nEXPLANATION: All.";
        when(claudeService.generateSqlFromQuestion("drop table")).thenReturn(claude);
        when(sqlExecutionService.execute("SELECT * FROM customers", 10))
                .thenThrow(new SecurityException("Forbidden keyword detected: DROP"));

        QueryResponse resp = ragQueryService.process(req("drop table"));

        assertThat(resp.getError()).contains("Query blocked for security");
        assertThat(resp.getSuggestion()).contains("SELECT");
    }

    @Test
    void process_genericException_fromClaude_returnsUnexpectedErrorResponse() {
        when(claudeService.generateSqlFromQuestion("fail"))
                .thenThrow(new RuntimeException("API connection failed"));

        QueryResponse resp = ragQueryService.process(req("fail"));

        assertThat(resp.getError()).contains("unexpected error");
        assertThat(resp.getSuggestion()).contains("API key");
    }

    @Test
    void process_noSqlFoundInResponse_returnsUnexpectedError() {
        // Response has no ```sql block and no SELECT/WITH line
        when(claudeService.generateSqlFromQuestion("vague question"))
                .thenReturn("I cannot answer that. Please rephrase.");

        QueryResponse resp = ragQueryService.process(req("vague question"));

        assertThat(resp.getError()).isNotBlank();
        assertThat(resp.getSuggestion()).contains("API key");
    }

    @Test
    void process_errorResponse_hasNullColumns() {
        when(claudeService.generateSqlFromQuestion("fail"))
                .thenThrow(new RuntimeException("error"));

        QueryResponse resp = ragQueryService.process(req("fail"));

        assertThat(resp.getColumns()).isNull();
        assertThat(resp.getRows()).isNull();
    }
}
