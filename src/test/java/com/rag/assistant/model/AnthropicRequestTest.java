package com.rag.assistant.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for AnthropicRequest and its nested Message type.
 */
class AnthropicRequestTest {

    // ── Builder ────────────────────────────────────────────────────────────────

    @Test
    void builder_createsRequestWithAllFields() {
        AnthropicRequest request = AnthropicRequest.builder()
                .model("claude-opus-4-6")
                .maxTokens(2048)
                .system("You are an SQL expert.")
                .messages(List.of(
                        AnthropicRequest.Message.builder()
                                .role("user")
                                .content("Show me all customers")
                                .build()))
                .build();

        assertThat(request.getModel()).isEqualTo("claude-opus-4-6");
        assertThat(request.getMaxTokens()).isEqualTo(2048);
        assertThat(request.getSystem()).isEqualTo("You are an SQL expert.");
        assertThat(request.getMessages()).hasSize(1);
        assertThat(request.getMessages().get(0).getRole()).isEqualTo("user");
        assertThat(request.getMessages().get(0).getContent()).isEqualTo("Show me all customers");
    }

    @Test
    void noArgsConstructor_fieldsDefaultToNull() {
        AnthropicRequest request = new AnthropicRequest();

        assertThat(request.getModel()).isNull();
        assertThat(request.getSystem()).isNull();
        assertThat(request.getMessages()).isNull();
        assertThat(request.getMaxTokens()).isEqualTo(0);
    }

    @Test
    void allArgsConstructor_setsAllFields() {
        List<AnthropicRequest.Message> messages = List.of(
                new AnthropicRequest.Message("user", "Hello"));
        AnthropicRequest request = new AnthropicRequest("claude-opus-4-6", 1024, "system", messages);

        assertThat(request.getModel()).isEqualTo("claude-opus-4-6");
        assertThat(request.getMaxTokens()).isEqualTo(1024);
        assertThat(request.getSystem()).isEqualTo("system");
        assertThat(request.getMessages()).isEqualTo(messages);
    }

    @Test
    void settersAndGetters_workCorrectly() {
        AnthropicRequest request = new AnthropicRequest();
        request.setModel("claude-haiku-4-5-20251001");
        request.setMaxTokens(512);
        request.setSystem("Be concise.");
        request.setMessages(List.of());

        assertThat(request.getModel()).isEqualTo("claude-haiku-4-5-20251001");
        assertThat(request.getMaxTokens()).isEqualTo(512);
        assertThat(request.getSystem()).isEqualTo("Be concise.");
        assertThat(request.getMessages()).isEmpty();
    }

    // ── Message nested class ───────────────────────────────────────────────────

    @Test
    void message_builder_setsRoleAndContent() {
        AnthropicRequest.Message msg = AnthropicRequest.Message.builder()
                .role("assistant")
                .content("SELECT * FROM orders")
                .build();

        assertThat(msg.getRole()).isEqualTo("assistant");
        assertThat(msg.getContent()).isEqualTo("SELECT * FROM orders");
    }

    @Test
    void message_noArgsConstructor_defaultsAreNull() {
        AnthropicRequest.Message msg = new AnthropicRequest.Message();

        assertThat(msg.getRole()).isNull();
        assertThat(msg.getContent()).isNull();
    }

    @Test
    void message_allArgsConstructor_setsFields() {
        AnthropicRequest.Message msg = new AnthropicRequest.Message("user", "query text");

        assertThat(msg.getRole()).isEqualTo("user");
        assertThat(msg.getContent()).isEqualTo("query text");
    }

    @Test
    void message_setters_updateValues() {
        AnthropicRequest.Message msg = new AnthropicRequest.Message();
        msg.setRole("user");
        msg.setContent("updated content");

        assertThat(msg.getRole()).isEqualTo("user");
        assertThat(msg.getContent()).isEqualTo("updated content");
    }

    @Test
    void request_multipleMessages_storedCorrectly() {
        AnthropicRequest request = AnthropicRequest.builder()
                .model("claude-opus-4-6")
                .maxTokens(1024)
                .messages(List.of(
                        new AnthropicRequest.Message("user", "first"),
                        new AnthropicRequest.Message("assistant", "second"),
                        new AnthropicRequest.Message("user", "third")))
                .build();

        assertThat(request.getMessages()).hasSize(3);
        assertThat(request.getMessages().get(1).getRole()).isEqualTo("assistant");
    }
}
