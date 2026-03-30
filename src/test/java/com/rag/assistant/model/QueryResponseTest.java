package com.rag.assistant.model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for QueryResponse (builder, all-args constructor, setters).
 */
class QueryResponseTest {

    @Test
    void builder_createsResponseWithAllFields() {
        List<String> columns = List.of("ID", "NAME");
        List<Map<String, Object>> rows = List.of(Map.of("ID", 1, "NAME", "Alice"));

        QueryResponse resp = QueryResponse.builder()
                .originalQuery("show customers")
                .generatedSql("SELECT * FROM customers")
                .explanation("Gets all customers")
                .columns(columns)
                .rows(rows)
                .rowCount(1)
                .executionTimeMs(42L)
                .build();

        assertThat(resp.getOriginalQuery()).isEqualTo("show customers");
        assertThat(resp.getGeneratedSql()).isEqualTo("SELECT * FROM customers");
        assertThat(resp.getExplanation()).isEqualTo("Gets all customers");
        assertThat(resp.getColumns()).isEqualTo(columns);
        assertThat(resp.getRows()).isEqualTo(rows);
        assertThat(resp.getRowCount()).isEqualTo(1);
        assertThat(resp.getExecutionTimeMs()).isEqualTo(42L);
    }

    @Test
    void builder_errorResponse_setsErrorAndSuggestion() {
        QueryResponse resp = QueryResponse.builder()
                .originalQuery("bad query")
                .error("SQL failed")
                .suggestion("Try rephrasing")
                .build();

        assertThat(resp.getError()).isEqualTo("SQL failed");
        assertThat(resp.getSuggestion()).isEqualTo("Try rephrasing");
        assertThat(resp.getGeneratedSql()).isNull();
        assertThat(resp.getColumns()).isNull();
    }

    @Test
    void noArgsConstructor_allFieldsDefaultToNullOrZero() {
        QueryResponse resp = new QueryResponse();

        assertThat(resp.getOriginalQuery()).isNull();
        assertThat(resp.getGeneratedSql()).isNull();
        assertThat(resp.getExplanation()).isNull();
        assertThat(resp.getColumns()).isNull();
        assertThat(resp.getRows()).isNull();
        assertThat(resp.getRowCount()).isEqualTo(0);
        assertThat(resp.getExecutionTimeMs()).isEqualTo(0L);
        assertThat(resp.getError()).isNull();
        assertThat(resp.getSuggestion()).isNull();
    }

    @Test
    void setters_updateAllFields() {
        QueryResponse resp = new QueryResponse();
        resp.setOriginalQuery("q");
        resp.setGeneratedSql("SELECT 1");
        resp.setExplanation("Gets 1");
        resp.setColumns(List.of("COL"));
        resp.setRows(List.of());
        resp.setRowCount(5);
        resp.setExecutionTimeMs(100L);
        resp.setError("err");
        resp.setSuggestion("hint");

        assertThat(resp.getOriginalQuery()).isEqualTo("q");
        assertThat(resp.getGeneratedSql()).isEqualTo("SELECT 1");
        assertThat(resp.getExplanation()).isEqualTo("Gets 1");
        assertThat(resp.getColumns()).containsExactly("COL");
        assertThat(resp.getRows()).isEmpty();
        assertThat(resp.getRowCount()).isEqualTo(5);
        assertThat(resp.getExecutionTimeMs()).isEqualTo(100L);
        assertThat(resp.getError()).isEqualTo("err");
        assertThat(resp.getSuggestion()).isEqualTo("hint");
    }

    @Test
    void allArgsConstructor_setsAllFields() {
        List<String> cols = List.of("ID");
        List<Map<String, Object>> rows = List.of();

        QueryResponse resp = new QueryResponse(
                "query", "SELECT 1", "explanation", cols, rows, 0, 10L, null, null);

        assertThat(resp.getOriginalQuery()).isEqualTo("query");
        assertThat(resp.getGeneratedSql()).isEqualTo("SELECT 1");
        assertThat(resp.getColumns()).isEqualTo(cols);
        assertThat(resp.getExecutionTimeMs()).isEqualTo(10L);
    }
}
