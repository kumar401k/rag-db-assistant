package com.rag.assistant.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

/**
 * Tests for SqlExecutionService covering:
 *  - Happy-path SELECT execution (columns, rows, maxRows, timing, JOIN, CTE, aggregation)
 *  - Type sanitisation (BigDecimal, null, plain types)
 *  - Security validation (statements that don't start with SELECT/WITH)
 *  - Forbidden-keyword detection embedded inside SELECT statements
 *  - SqlExecutionException and ExecutionResult record accessors
 */
@SpringBootTest
class SqlExecutionServiceTest {

    @Autowired
    private SqlExecutionService sqlExecutionService;

    // ── Happy-path SELECT tests ────────────────────────────────────────────────

    @Test
    void execute_simpleSelect_returnsExpectedColumns() {
        SqlExecutionService.ExecutionResult result =
                sqlExecutionService.execute("SELECT * FROM customers", 50);

        assertThat(result.columns())
                .containsExactlyInAnyOrder("ID", "FIRST_NAME", "LAST_NAME", "EMAIL",
                        "CITY", "COUNTRY", "CREATED_AT");
    }

    @Test
    void execute_simpleSelect_returnsNonEmptyRows() {
        SqlExecutionService.ExecutionResult result =
                sqlExecutionService.execute("SELECT * FROM customers", 50);

        assertThat(result.rows()).isNotEmpty();
    }

    @Test
    void execute_maxRows_limitsResultCount() {
        SqlExecutionService.ExecutionResult all =
                sqlExecutionService.execute("SELECT * FROM customers", 100);
        SqlExecutionService.ExecutionResult limited =
                sqlExecutionService.execute("SELECT * FROM customers", 2);

        assertThat(limited.rows().size()).isLessThanOrEqualTo(2);
        assertThat(all.rows().size()).isGreaterThan(limited.rows().size());
    }

    @Test
    void execute_executionTimeMs_isNonNegative() {
        SqlExecutionService.ExecutionResult result =
                sqlExecutionService.execute("SELECT * FROM customers", 10);

        assertThat(result.executionTimeMs()).isGreaterThanOrEqualTo(0L);
    }

    @Test
    void execute_cteQuery_worksCorrectly() {
        SqlExecutionService.ExecutionResult result = sqlExecutionService.execute(
                "WITH cust AS (SELECT id, first_name FROM customers) SELECT * FROM cust", 10);

        assertThat(result.rows()).isNotEmpty();
        assertThat(result.columns()).contains("ID", "FIRST_NAME");
    }

    @Test
    void execute_aggregationWithGroupBy_returnsGroupedRows() {
        SqlExecutionService.ExecutionResult result = sqlExecutionService.execute(
                "SELECT COUNT(*) AS cnt FROM customers", 10);

        assertThat(result.rows()).hasSize(1);
        assertThat(result.columns()).contains("CNT");
    }

    @Test
    void execute_joinQuery_returnsCrossTableColumns() {
        SqlExecutionService.ExecutionResult result = sqlExecutionService.execute(
                "SELECT c.first_name, p.name AS product_name " +
                "FROM customers c " +
                "JOIN orders o ON o.customer_id = c.id " +
                "JOIN order_items oi ON oi.order_id = o.id " +
                "JOIN products p ON p.id = oi.product_id " +
                "LIMIT 5", 10);

        assertThat(result.columns()).containsExactlyInAnyOrder("FIRST_NAME", "PRODUCT_NAME");
        assertThat(result.rows()).isNotEmpty();
    }

    @Test
    void execute_allTablesAccessible() {
        assertThatNoException().isThrownBy(() ->
                sqlExecutionService.execute("SELECT COUNT(*) FROM categories", 1));
        assertThatNoException().isThrownBy(() ->
                sqlExecutionService.execute("SELECT COUNT(*) FROM products", 1));
        assertThatNoException().isThrownBy(() ->
                sqlExecutionService.execute("SELECT COUNT(*) FROM orders", 1));
        assertThatNoException().isThrownBy(() ->
                sqlExecutionService.execute("SELECT COUNT(*) FROM order_items", 1));
    }

    // ── Type sanitisation tests ────────────────────────────────────────────────

    @Test
    void execute_bigDecimalColumn_returnsBigDecimalType() {
        SqlExecutionService.ExecutionResult result =
                sqlExecutionService.execute("SELECT price FROM products LIMIT 1", 1);

        assertThat(result.rows()).isNotEmpty();
        Object price = result.rows().get(0).get("PRICE");
        assertThat(price).isInstanceOf(BigDecimal.class);
    }

    @Test
    void execute_nullLiteral_returnedAsNull() {
        SqlExecutionService.ExecutionResult result =
                sqlExecutionService.execute("SELECT CAST(NULL AS VARCHAR) AS null_col FROM customers LIMIT 1", 1);

        assertThat(result.rows()).isNotEmpty();
        assertThat(result.rows().get(0).get("NULL_COL")).isNull();
    }

    @Test
    void execute_integerColumn_returnedAsInteger() {
        SqlExecutionService.ExecutionResult result =
                sqlExecutionService.execute("SELECT stock_quantity FROM products LIMIT 1", 1);

        assertThat(result.rows()).isNotEmpty();
        Object qty = result.rows().get(0).get("STOCK_QUANTITY");
        assertThat(qty).isInstanceOf(Number.class);
    }

    @Test
    void execute_stringColumn_returnedAsString() {
        SqlExecutionService.ExecutionResult result =
                sqlExecutionService.execute("SELECT first_name FROM customers LIMIT 1", 1);

        assertThat(result.rows()).isNotEmpty();
        Object name = result.rows().get(0).get("FIRST_NAME");
        assertThat(name).isInstanceOf(String.class);
    }

    // ── Security: statements not starting with SELECT / WITH ──────────────────

    @Test
    void execute_insertStatement_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute(
                        "INSERT INTO customers VALUES (99,'X','Y','z@z.com','NY','US','2024-01-01')", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Only SELECT queries are permitted");
    }

    @Test
    void execute_deleteStatement_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute("DELETE FROM orders", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Only SELECT queries are permitted");
    }

    @Test
    void execute_updateStatement_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute("UPDATE customers SET city = 'X' WHERE id = 1", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Only SELECT queries are permitted");
    }

    @Test
    void execute_dropStatement_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute("DROP TABLE customers", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Only SELECT queries are permitted");
    }

    @Test
    void execute_createStatement_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute("CREATE TABLE foo (id INT)", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Only SELECT queries are permitted");
    }

    @Test
    void execute_alterStatement_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute("ALTER TABLE customers ADD COLUMN foo VARCHAR(10)", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Only SELECT queries are permitted");
    }

    @Test
    void execute_truncateStatement_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute("TRUNCATE TABLE customers", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Only SELECT queries are permitted");
    }

    @Test
    void execute_execStatement_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute("EXEC some_procedure()", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Only SELECT queries are permitted");
    }

    @Test
    void execute_executeStatement_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute("EXECUTE some_procedure()", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Only SELECT queries are permitted");
    }

    // ── Security: forbidden keywords embedded inside SELECT ────────────────────

    @Test
    void execute_dropKeywordInsideSelect_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute(
                        "SELECT * FROM customers; DROP TABLE customers", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("DROP");
    }

    @Test
    void execute_deleteKeywordInsideSelect_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute(
                        "SELECT * FROM customers; DELETE FROM customers", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("DELETE");
    }

    @Test
    void execute_insertKeywordInsideSelect_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute(
                        "SELECT * FROM customers WHERE last_name = 'INSERT'", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("INSERT");
    }

    @Test
    void execute_updateKeywordInsideSelect_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute(
                        "SELECT * FROM customers WHERE last_name = 'UPDATE'", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("UPDATE");
    }

    @Test
    void execute_createKeywordInsideSelect_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute(
                        "SELECT * FROM customers; CREATE TABLE hack(id INT)", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("CREATE");
    }

    @Test
    void execute_alterKeywordInsideSelect_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute(
                        "SELECT * FROM customers; ALTER TABLE customers ADD x INT", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("ALTER");
    }

    @Test
    void execute_truncateKeywordInsideSelect_throwsSecurityException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute(
                        "SELECT * FROM customers; TRUNCATE TABLE customers", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("TRUNCATE");
    }

    @Test
    void execute_execKeywordInsideSelect_throwsSecurityException() {
        // A table or alias name that contains EXEC is also blocked (conservative approach)
        assertThatThrownBy(() ->
                sqlExecutionService.execute(
                        "SELECT * FROM exec_log", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("EXEC");
    }

    @Test
    void execute_executeKeywordInsideSelect_throwsSecurityException() {
        // "execute_log" table name upper-cased to "EXECUTE_LOG" which contains "EXEC"
        // (EXEC is checked before EXECUTE in the forbidden list)
        assertThatThrownBy(() ->
                sqlExecutionService.execute(
                        "SELECT * FROM execute_log", 10))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("EXEC");
    }

    // ── Invalid SQL execution ──────────────────────────────────────────────────

    @Test
    void execute_nonExistentTable_throwsSqlExecutionException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute("SELECT * FROM nonexistent_table_xyz", 10))
                .isInstanceOf(SqlExecutionService.SqlExecutionException.class)
                .hasMessageContaining("SQL execution failed");
    }

    @Test
    void execute_syntaxError_throwsSqlExecutionException() {
        assertThatThrownBy(() ->
                sqlExecutionService.execute("SELECT FROM WHERE", 10))
                .isInstanceOf(SqlExecutionService.SqlExecutionException.class);
    }

    // ── SqlExecutionException accessors ───────────────────────────────────────

    @Test
    void sqlExecutionException_storesMessageAndSql() {
        SqlExecutionService.SqlExecutionException ex =
                new SqlExecutionService.SqlExecutionException("test error", "SELECT 1");

        assertThat(ex.getMessage()).isEqualTo("test error");
        assertThat(ex.getSql()).isEqualTo("SELECT 1");
    }

    @Test
    void sqlExecutionException_isRuntimeException() {
        SqlExecutionService.SqlExecutionException ex =
                new SqlExecutionService.SqlExecutionException("err", "SELECT 1");

        assertThat(ex).isInstanceOf(RuntimeException.class);
    }

    // ── ExecutionResult record ─────────────────────────────────────────────────

    @Test
    void executionResult_record_holdsAllValues() {
        List<String> cols = List.of("ID", "NAME");
        List<Map<String, Object>> rows = List.of(Map.of("ID", 1, "NAME", "Alice"));
        SqlExecutionService.ExecutionResult result =
                new SqlExecutionService.ExecutionResult(cols, rows, 42L);

        assertThat(result.columns()).isEqualTo(cols);
        assertThat(result.rows()).isEqualTo(rows);
        assertThat(result.executionTimeMs()).isEqualTo(42L);
    }
}
