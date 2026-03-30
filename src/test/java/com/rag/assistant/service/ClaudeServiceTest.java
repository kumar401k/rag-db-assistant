package com.rag.assistant.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.assistant.config.AnthropicConfig;
import com.rag.assistant.model.AnthropicRequest;
import com.rag.assistant.model.AnthropicResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ClaudeService covering:
 *  - Successful API call returns Claude's text content
 *  - Null response body throws RuntimeException
 *  - Empty content list returns empty string
 *  - Correct headers and model/tokens are forwarded to the API
 *  - Schema context is retrieved from SchemaContextService
 */
@ExtendWith(MockitoExtension.class)
class ClaudeServiceTest {

    @Mock private RestTemplate restTemplate;
    @Mock private AnthropicConfig config;
    @Mock private SchemaContextService schemaContextService;
    @Mock private ObjectMapper objectMapper;

    @InjectMocks
    private ClaudeService claudeService;

    // ── Shared helpers ─────────────────────────────────────────────────────────

    private void stubConfig() {
        when(config.getModel()).thenReturn("claude-opus-4-6");
        when(config.getMaxTokens()).thenReturn(2048);
        when(config.getKey()).thenReturn("test-api-key");
        when(config.getUrl()).thenReturn("https://api.anthropic.com/v1/messages");
    }

    private ResponseEntity<AnthropicResponse> successResponse(String text) {
        AnthropicResponse body = new AnthropicResponse();
        body.setContent(List.of(new AnthropicResponse.ContentBlock("text", text)));
        return ResponseEntity.ok(body);
    }

    // ── Happy-path tests ───────────────────────────────────────────────────────

    @Test
    void generateSqlFromQuestion_success_returnsClaudeText() {
        stubConfig();
        when(schemaContextService.getSchemaContext()).thenReturn("SCHEMA");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST),
                any(HttpEntity.class), eq(AnthropicResponse.class)))
                .thenReturn(successResponse("```sql\nSELECT * FROM customers\n```"));

        String result = claudeService.generateSqlFromQuestion("show all customers");

        assertThat(result).contains("SELECT * FROM customers");
    }

    @Test
    void generateSqlFromQuestion_callsSchemaContextService() {
        stubConfig();
        when(schemaContextService.getSchemaContext()).thenReturn("MY_SCHEMA");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST),
                any(HttpEntity.class), eq(AnthropicResponse.class)))
                .thenReturn(successResponse("some SQL"));

        claudeService.generateSqlFromQuestion("test question");

        verify(schemaContextService).getSchemaContext();
    }

    @Test
    void generateSqlFromQuestion_sendsCorrectModelAndTokens() {
        stubConfig();
        when(schemaContextService.getSchemaContext()).thenReturn("SCHEMA");

        ArgumentCaptor<HttpEntity<AnthropicRequest>> captor = ArgumentCaptor.forClass(
                (Class) HttpEntity.class);
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST),
                captor.capture(), eq(AnthropicResponse.class)))
                .thenReturn(successResponse("SQL result"));

        claudeService.generateSqlFromQuestion("query");

        AnthropicRequest sentRequest = captor.getValue().getBody();
        assertThat(sentRequest).isNotNull();
        assertThat(sentRequest.getModel()).isEqualTo("claude-opus-4-6");
        assertThat(sentRequest.getMaxTokens()).isEqualTo(2048);
    }

    @Test
    void generateSqlFromQuestion_sendsCorrectApiHeaders() {
        stubConfig();
        when(schemaContextService.getSchemaContext()).thenReturn("SCHEMA");

        ArgumentCaptor<HttpEntity<AnthropicRequest>> captor = ArgumentCaptor.forClass(
                (Class) HttpEntity.class);
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST),
                captor.capture(), eq(AnthropicResponse.class)))
                .thenReturn(successResponse("SQL"));

        claudeService.generateSqlFromQuestion("query");

        HttpHeaders headers = captor.getValue().getHeaders();
        assertThat(headers.getFirst("x-api-key")).isEqualTo("test-api-key");
        assertThat(headers.getFirst("anthropic-version")).isEqualTo("2023-06-01");
        assertThat(headers.getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
    }

    @Test
    void generateSqlFromQuestion_userMessageAddedToRequest() {
        stubConfig();
        when(schemaContextService.getSchemaContext()).thenReturn("SCHEMA");

        ArgumentCaptor<HttpEntity<AnthropicRequest>> captor = ArgumentCaptor.forClass(
                (Class) HttpEntity.class);
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST),
                captor.capture(), eq(AnthropicResponse.class)))
                .thenReturn(successResponse("SQL"));

        claudeService.generateSqlFromQuestion("find all orders");

        AnthropicRequest sentRequest = captor.getValue().getBody();
        assertThat(sentRequest).isNotNull();
        assertThat(sentRequest.getMessages()).hasSize(1);
        assertThat(sentRequest.getMessages().get(0).getRole()).isEqualTo("user");
        assertThat(sentRequest.getMessages().get(0).getContent()).isEqualTo("find all orders");
    }

    @Test
    void generateSqlFromQuestion_systemPromptContainsSchemaAndRules() {
        stubConfig();
        when(schemaContextService.getSchemaContext()).thenReturn("INJECTED_SCHEMA_CONTEXT");

        ArgumentCaptor<HttpEntity<AnthropicRequest>> captor = ArgumentCaptor.forClass(
                (Class) HttpEntity.class);
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST),
                captor.capture(), eq(AnthropicResponse.class)))
                .thenReturn(successResponse("SQL"));

        claudeService.generateSqlFromQuestion("query");

        AnthropicRequest sentRequest = captor.getValue().getBody();
        assertThat(sentRequest.getSystem())
                .contains("INJECTED_SCHEMA_CONTEXT")
                .contains("STRICT RULES")
                .contains("SELECT");
    }

    // ── Error-path tests ───────────────────────────────────────────────────────

    @Test
    void generateSqlFromQuestion_nullResponseBody_throwsRuntimeException() {
        stubConfig();
        when(schemaContextService.getSchemaContext()).thenReturn("SCHEMA");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST),
                any(HttpEntity.class), eq(AnthropicResponse.class)))
                .thenReturn(ResponseEntity.ok(null));

        assertThatThrownBy(() -> claudeService.generateSqlFromQuestion("test"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Empty response from Claude API");
    }

    @Test
    void generateSqlFromQuestion_emptyContentList_returnsEmptyString() {
        stubConfig();
        when(schemaContextService.getSchemaContext()).thenReturn("SCHEMA");

        AnthropicResponse body = new AnthropicResponse();
        body.setContent(List.of());
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST),
                any(HttpEntity.class), eq(AnthropicResponse.class)))
                .thenReturn(ResponseEntity.ok(body));

        String result = claudeService.generateSqlFromQuestion("test");

        assertThat(result).isEmpty();
    }

    @Test
    void generateSqlFromQuestion_restTemplateThrows_propagatesException() {
        stubConfig();
        when(schemaContextService.getSchemaContext()).thenReturn("SCHEMA");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST),
                any(HttpEntity.class), eq(AnthropicResponse.class)))
                .thenThrow(new RuntimeException("Connection refused"));

        assertThatThrownBy(() -> claudeService.generateSqlFromQuestion("test"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Connection refused");
    }
}
