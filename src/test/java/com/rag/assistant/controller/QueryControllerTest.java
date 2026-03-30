package com.rag.assistant.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.assistant.model.QueryRequest;
import com.rag.assistant.model.QueryResponse;
import com.rag.assistant.service.RagQueryService;
import com.rag.assistant.service.SchemaContextService;
import com.rag.assistant.service.SqlExecutionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web-layer tests for QueryController and GlobalExceptionHandler.
 * Uses @WebMvcTest so only the MVC slice is loaded (no DB, no real services).
 */
@WebMvcTest(QueryController.class)
class QueryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private RagQueryService ragQueryService;

    @MockBean
    private SchemaContextService schemaContextService;

    // ── POST /api/query — happy path ──────────────────────────────────────────

    @Test
    void postQuery_validRequest_returns200WithQueryResponse() throws Exception {
        QueryResponse response = QueryResponse.builder()
                .originalQuery("show customers")
                .generatedSql("SELECT * FROM customers")
                .explanation("Gets all customers")
                .columns(List.of("ID", "FIRST_NAME"))
                .rows(List.of(Map.of("ID", 1, "FIRST_NAME", "Alice")))
                .rowCount(1)
                .executionTimeMs(12L)
                .build();

        when(ragQueryService.process(any())).thenReturn(response);

        mockMvc.perform(post("/api/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"show customers\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generatedSql").value("SELECT * FROM customers"))
                .andExpect(jsonPath("$.explanation").value("Gets all customers"))
                .andExpect(jsonPath("$.rowCount").value(1))
                .andExpect(jsonPath("$.columns[0]").value("ID"));
    }

    @Test
    void postQuery_withCustomMaxRows_passedToService() throws Exception {
        when(ragQueryService.process(any())).thenReturn(QueryResponse.builder().build());

        mockMvc.perform(post("/api/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"show products\",\"maxRows\":5}"))
                .andExpect(status().isOk());

        verify(ragQueryService).process(any(QueryRequest.class));
    }

    // ── POST /api/query — validation errors (GlobalExceptionHandler) ───────────

    @Test
    void postQuery_blankQuery_returns400WithValidationError() throws Exception {
        mockMvc.perform(post("/api/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Validation failed")))
                .andExpect(jsonPath("$.suggestion", containsString("query")));
    }

    @Test
    void postQuery_missingQueryField_returns400() throws Exception {
        mockMvc.perform(post("/api/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void postQuery_nullQuery_returns400() throws Exception {
        mockMvc.perform(post("/api/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":null}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postQuery_whitespaceOnlyQuery_returns400() throws Exception {
        mockMvc.perform(post("/api/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Validation failed")));
    }

    // ── POST /api/query — exception handling (GlobalExceptionHandler) ──────────

    @Test
    void postQuery_serviceThrowsSecurityException_returns403() throws Exception {
        when(ragQueryService.process(any()))
                .thenThrow(new SecurityException("DROP TABLE detected"));

        mockMvc.perform(post("/api/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"drop all tables\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DROP TABLE detected"))
                .andExpect(jsonPath("$.suggestion").value("Only SELECT queries are allowed."));
    }

    @Test
    void postQuery_serviceThrowsGenericException_returns500() throws Exception {
        when(ragQueryService.process(any()))
                .thenThrow(new RuntimeException("Unexpected internal failure"));

        mockMvc.perform(post("/api/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"some query\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error", containsString("Unexpected internal failure")))
                .andExpect(jsonPath("$.suggestion").value("Check application logs for details."));
    }

    // ── GET /api/schema ────────────────────────────────────────────────────────

    @Test
    void getSchema_returns200WithSchemaContext() throws Exception {
        when(schemaContextService.getSchemaContext()).thenReturn("TABLE: CUSTOMERS\nTABLE: PRODUCTS");

        mockMvc.perform(get("/api/schema"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schemaContext").value("TABLE: CUSTOMERS\nTABLE: PRODUCTS"));
    }

    @Test
    void getSchema_callsSchemaContextService() throws Exception {
        when(schemaContextService.getSchemaContext()).thenReturn("SCHEMA");

        mockMvc.perform(get("/api/schema"))
                .andExpect(status().isOk());

        verify(schemaContextService).getSchemaContext();
    }

    // ── GET /api/health ────────────────────────────────────────────────────────

    @Test
    void getHealth_returns200WithUpStatus() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("RAG DB Assistant"))
                .andExpect(jsonPath("$.version").value("1.0.0"));
    }

    // ── GET /api/examples ──────────────────────────────────────────────────────

    @Test
    void getExamples_returns200WithDescriptionAndExamples() throws Exception {
        mockMvc.perform(get("/api/examples"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").exists())
                .andExpect(jsonPath("$.examples").isArray())
                .andExpect(jsonPath("$.examples", hasSize(10)));
    }

    @Test
    void getExamples_examplesContainExpectedQueries() throws Exception {
        mockMvc.perform(get("/api/examples"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.examples[0]", containsString("USA")));
    }

    // ── POST /api/schema/refresh ───────────────────────────────────────────────

    @Test
    void postSchemaRefresh_returns200WithStatus() throws Exception {
        mockMvc.perform(post("/api/schema/refresh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Schema cache invalidated"));
    }

    @Test
    void postSchemaRefresh_callsInvalidateCache() throws Exception {
        mockMvc.perform(post("/api/schema/refresh"))
                .andExpect(status().isOk());

        verify(schemaContextService).invalidateCache();
    }
}
