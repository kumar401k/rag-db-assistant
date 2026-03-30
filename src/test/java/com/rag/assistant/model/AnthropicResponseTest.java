package com.rag.assistant.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for AnthropicResponse and its nested types (ContentBlock, Usage).
 */
class AnthropicResponseTest {

    // ── getTextContent ─────────────────────────────────────────────────────────

    @Test
    void getTextContent_singleTextBlock_returnsText() {
        AnthropicResponse resp = new AnthropicResponse();
        resp.setContent(List.of(new AnthropicResponse.ContentBlock("text", "Hello SQL")));

        assertThat(resp.getTextContent()).isEqualTo("Hello SQL");
    }

    @Test
    void getTextContent_nullContent_returnsEmptyString() {
        AnthropicResponse resp = new AnthropicResponse();
        // content is null by default (no setter called)

        assertThat(resp.getTextContent()).isEmpty();
    }

    @Test
    void getTextContent_emptyContentList_returnsEmptyString() {
        AnthropicResponse resp = new AnthropicResponse();
        resp.setContent(List.of());

        assertThat(resp.getTextContent()).isEmpty();
    }

    @Test
    void getTextContent_nonTextBlock_returnsEmptyString() {
        AnthropicResponse resp = new AnthropicResponse();
        resp.setContent(List.of(new AnthropicResponse.ContentBlock("tool_use", "some tool data")));

        assertThat(resp.getTextContent()).isEmpty();
    }

    @Test
    void getTextContent_mixedBlocks_returnsFirstTextBlock() {
        AnthropicResponse resp = new AnthropicResponse();
        resp.setContent(List.of(
                new AnthropicResponse.ContentBlock("tool_use", "tool data"),
                new AnthropicResponse.ContentBlock("text", "First text"),
                new AnthropicResponse.ContentBlock("text", "Second text")
        ));

        assertThat(resp.getTextContent()).isEqualTo("First text");
    }

    // ── All-args constructor and field accessors ───────────────────────────────

    @Test
    void allArgsConstructor_populatesAllFields() {
        AnthropicResponse.Usage usage = new AnthropicResponse.Usage(100, 200);
        AnthropicResponse.ContentBlock block = new AnthropicResponse.ContentBlock("text", "SELECT 1");

        AnthropicResponse resp = new AnthropicResponse(
                "msg_001", "message", "assistant",
                List.of(block), "claude-opus-4-6", "end_turn", usage);

        assertThat(resp.getId()).isEqualTo("msg_001");
        assertThat(resp.getType()).isEqualTo("message");
        assertThat(resp.getRole()).isEqualTo("assistant");
        assertThat(resp.getModel()).isEqualTo("claude-opus-4-6");
        assertThat(resp.getStopReason()).isEqualTo("end_turn");
        assertThat(resp.getContent()).hasSize(1);
        assertThat(resp.getUsage()).isNotNull();
    }

    @Test
    void settersAndGetters_workCorrectly() {
        AnthropicResponse resp = new AnthropicResponse();
        resp.setId("id-1");
        resp.setType("message");
        resp.setRole("assistant");
        resp.setModel("claude-opus-4-6");
        resp.setStopReason("end_turn");

        assertThat(resp.getId()).isEqualTo("id-1");
        assertThat(resp.getType()).isEqualTo("message");
        assertThat(resp.getRole()).isEqualTo("assistant");
        assertThat(resp.getModel()).isEqualTo("claude-opus-4-6");
        assertThat(resp.getStopReason()).isEqualTo("end_turn");
    }

    // ── ContentBlock ───────────────────────────────────────────────────────────

    @Test
    void contentBlock_noArgsConstructor_defaultsAreNull() {
        AnthropicResponse.ContentBlock block = new AnthropicResponse.ContentBlock();

        assertThat(block.getType()).isNull();
        assertThat(block.getText()).isNull();
    }

    @Test
    void contentBlock_allArgsConstructor_setsFields() {
        AnthropicResponse.ContentBlock block =
                new AnthropicResponse.ContentBlock("text", "SELECT * FROM customers");

        assertThat(block.getType()).isEqualTo("text");
        assertThat(block.getText()).isEqualTo("SELECT * FROM customers");
    }

    @Test
    void contentBlock_setters_updateFields() {
        AnthropicResponse.ContentBlock block = new AnthropicResponse.ContentBlock();
        block.setType("text");
        block.setText("Hello");

        assertThat(block.getType()).isEqualTo("text");
        assertThat(block.getText()).isEqualTo("Hello");
    }

    // ── Usage ─────────────────────────────────────────────────────────────────

    @Test
    void usage_allArgsConstructor_setsTokenCounts() {
        AnthropicResponse.Usage usage = new AnthropicResponse.Usage(150, 300);

        assertThat(usage.getInputTokens()).isEqualTo(150);
        assertThat(usage.getOutputTokens()).isEqualTo(300);
    }

    @Test
    void usage_noArgsConstructor_defaultsToZero() {
        AnthropicResponse.Usage usage = new AnthropicResponse.Usage();

        assertThat(usage.getInputTokens()).isEqualTo(0);
        assertThat(usage.getOutputTokens()).isEqualTo(0);
    }

    @Test
    void usage_setters_updateValues() {
        AnthropicResponse.Usage usage = new AnthropicResponse.Usage();
        usage.setInputTokens(42);
        usage.setOutputTokens(99);

        assertThat(usage.getInputTokens()).isEqualTo(42);
        assertThat(usage.getOutputTokens()).isEqualTo(99);
    }
}
