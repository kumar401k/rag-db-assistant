package com.rag.assistant.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for SchemaContextService covering:
 *  - Schema context content (tables, headers, sample rows, FK relationships, end marker)
 *  - Cache hit: second call returns same String instance
 *  - Cache invalidation: rebuild produces an equal but distinct String
 */
@SpringBootTest
class SchemaContextServiceTest {

    @Autowired
    private SchemaContextService schemaContextService;

    @BeforeEach
    void clearCache() {
        // Start each test with a fresh build
        schemaContextService.invalidateCache();
    }

    // ── Content assertions ─────────────────────────────────────────────────────

    @Test
    void getSchemaContext_isNotBlank() {
        assertThat(schemaContextService.getSchemaContext()).isNotBlank();
    }

    @Test
    void getSchemaContext_containsAllExpectedTableNames() {
        String ctx = schemaContextService.getSchemaContext();
        assertThat(ctx)
                .contains("CUSTOMERS")
                .contains("PRODUCTS")
                .contains("ORDERS")
                .contains("ORDER_ITEMS")
                .contains("CATEGORIES");
    }

    @Test
    void getSchemaContext_containsSchemaHeader() {
        assertThat(schemaContextService.getSchemaContext())
                .contains("=== DATABASE SCHEMA CONTEXT ===");
    }

    @Test
    void getSchemaContext_containsEndMarker() {
        assertThat(schemaContextService.getSchemaContext())
                .contains("=== END SCHEMA CONTEXT ===");
    }

    @Test
    void getSchemaContext_containsForeignKeySection() {
        assertThat(schemaContextService.getSchemaContext())
                .contains("FOREIGN KEY RELATIONSHIPS");
    }

    @Test
    void getSchemaContext_containsDomainSummary() {
        String ctx = schemaContextService.getSchemaContext();
        assertThat(ctx)
                .contains("DOMAIN SUMMARY")
                .contains("e-commerce");
    }

    @Test
    void getSchemaContext_containsSampleRowsSection() {
        assertThat(schemaContextService.getSchemaContext())
                .contains("Sample rows");
    }

    @Test
    void getSchemaContext_containsTableCount() {
        // "TABLES (5 total):" is produced by buildSchemaContext
        assertThat(schemaContextService.getSchemaContext())
                .contains("TABLES (");
    }

    @Test
    void getSchemaContext_containsColumnKeyword() {
        assertThat(schemaContextService.getSchemaContext())
                .contains("Columns:");
    }

    @Test
    void getSchemaContext_containsPrimaryKeyInfo() {
        assertThat(schemaContextService.getSchemaContext())
                .contains("Primary Key:");
    }

    @Test
    void getSchemaContext_containsRowCount() {
        assertThat(schemaContextService.getSchemaContext())
                .contains("Row count:");
    }

    @Test
    void getSchemaContext_containsH2DatabaseLine() {
        assertThat(schemaContextService.getSchemaContext())
                .contains("H2 In-Memory");
    }

    // ── Caching behaviour ──────────────────────────────────────────────────────

    @Test
    void getSchemaContext_secondCall_returnsCachedInstance() {
        String first = schemaContextService.getSchemaContext();
        String second = schemaContextService.getSchemaContext();

        // Same object reference proves the cache is returned without rebuilding
        assertThat(first).isSameAs(second);
    }

    @Test
    void invalidateCache_forcesRebuildWithEqualContent() {
        String first = schemaContextService.getSchemaContext();
        schemaContextService.invalidateCache();
        String second = schemaContextService.getSchemaContext();

        // Content must be identical after rebuild
        assertThat(second).isEqualTo(first);
        // But it must be a new String object (cache was cleared)
        assertThat(first).isNotSameAs(second);
    }

    @Test
    void invalidateCache_calledTwice_doesNotThrow() {
        schemaContextService.invalidateCache();
        schemaContextService.invalidateCache();
        // Should still be able to rebuild
        assertThat(schemaContextService.getSchemaContext()).isNotBlank();
    }
}
