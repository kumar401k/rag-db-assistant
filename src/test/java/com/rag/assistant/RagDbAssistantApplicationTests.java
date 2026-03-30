package com.rag.assistant;

import com.rag.assistant.service.SchemaContextService;
import com.rag.assistant.service.SqlExecutionService;
import com.rag.assistant.model.QueryRequest;
import com.rag.assistant.model.QueryResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Full-context integration tests.
 * Verifies that the Spring context starts, real services wire up correctly,
 * and the H2 database is seeded with expected data.
 */
@SpringBootTest
class RagDbAssistantApplicationTests {

    @Autowired
    private SchemaContextService schemaContextService;

    @Autowired
    private SqlExecutionService sqlExecutionService;

    // ── Context ────────────────────────────────────────────────────────────────

    @Test
    void contextLoads() {
        // Spring context starts without errors
    }

    // ── SchemaContextService integration ──────────────────────────────────────

    @Test
    void schemaContextIsBuilt() {
        String schema = schemaContextService.getSchemaContext();
        assertThat(schema).isNotBlank();
        assertThat(schema).contains("CUSTOMERS");
        assertThat(schema).contains("PRODUCTS");
        assertThat(schema).contains("ORDERS");
        assertThat(schema).contains("ORDER_ITEMS");
        assertThat(schema).contains("CATEGORIES");
    }

    @Test
    void schemaContextContainsRelationshipSummary() {
        String schema = schemaContextService.getSchemaContext();
        assertThat(schema).contains("DOMAIN SUMMARY");
        assertThat(schema).contains("e-commerce");
    }

    // ── SqlExecutionService integration ───────────────────────────────────────

    @Test
    void sqlExecutionReturnsCustomers() {
        SqlExecutionService.ExecutionResult result =
                sqlExecutionService.execute("SELECT * FROM customers", 10);
        assertThat(result.rows()).isNotEmpty();
        assertThat(result.columns()).contains("FIRST_NAME", "LAST_NAME", "EMAIL");
    }

    @Test
    void sqlExecutionRejectsInsert() {
        assertThrows(SecurityException.class, () ->
                sqlExecutionService.execute(
                        "INSERT INTO customers VALUES (99,'X','Y','z@z.com','NY','US','2024-01-01')", 10));
    }

    @Test
    void sqlExecutionRejectsDelete() {
        assertThrows(SecurityException.class, () ->
                sqlExecutionService.execute("DELETE FROM orders", 10));
    }

    @Test
    void aggregationQueryWorks() {
        SqlExecutionService.ExecutionResult result = sqlExecutionService.execute(
                "SELECT c.name, COUNT(p.id) as product_count FROM categories c " +
                "LEFT JOIN products p ON p.category_id = c.id GROUP BY c.id, c.name", 20);
        assertThat(result.rows()).isNotEmpty();
    }

    @Test
    void productsTableContainsExpectedData() {
        SqlExecutionService.ExecutionResult result =
                sqlExecutionService.execute("SELECT * FROM products", 50);
        assertThat(result.rows()).hasSizeGreaterThanOrEqualTo(10);
        assertThat(result.columns()).contains("NAME", "PRICE");
    }

    @Test
    void ordersTableHasStatusColumn() {
        SqlExecutionService.ExecutionResult result =
                sqlExecutionService.execute("SELECT DISTINCT status FROM orders", 10);
        assertThat(result.rows()).isNotEmpty();
        // Verify statuses are one of the expected values
        result.rows().forEach(row -> {
            String status = (String) row.get("STATUS");
            assertThat(status).isIn("PROCESSING", "SHIPPED", "DELIVERED");
        });
    }

    @Test
    void categoriesTableHasFiveRows() {
        SqlExecutionService.ExecutionResult result =
                sqlExecutionService.execute("SELECT COUNT(*) AS cnt FROM categories", 1);
        Object count = result.rows().get(0).get("CNT");
        assertThat(((Number) count).longValue()).isEqualTo(5L);
    }

    @Test
    void orderItemsJoinWithProducts_works() {
        SqlExecutionService.ExecutionResult result = sqlExecutionService.execute(
                "SELECT oi.quantity, p.name FROM order_items oi " +
                "JOIN products p ON p.id = oi.product_id LIMIT 5", 10);
        assertThat(result.rows()).isNotEmpty();
        assertThat(result.columns()).containsExactlyInAnyOrder("QUANTITY", "NAME");
    }
}
