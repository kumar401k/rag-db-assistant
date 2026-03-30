package com.rag.assistant.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

/**
 * SchemaContextService
 *
 * This is the RAG "retrieval" component for the database.
 * It introspects the live H2 schema (tables, columns, types, FK relationships,
 * row counts, and sample rows) and formats everything as a rich text context
 * block that is injected into the Claude system prompt.
 *
 * This is what makes the architecture "RAG" rather than plain prompt engineering:
 * the database schema is the knowledge base that is dynamically retrieved
 * and supplied as context to the LLM at query time.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SchemaContextService {

    private final DataSource dataSource;

    // Cache the schema context since it doesn't change at runtime
    private String cachedSchemaContext = null;

    /**
     * Returns a full schema context string suitable for injection into the Claude system prompt.
     * Result is cached after first call.
     */
    public String getSchemaContext() {
        if (cachedSchemaContext != null) return cachedSchemaContext;
        cachedSchemaContext = buildSchemaContext();
        return cachedSchemaContext;
    }

    /** Invalidate cache (call this if schema changes at runtime) */
    public void invalidateCache() {
        cachedSchemaContext = null;
    }

    // Private helpers
    private String buildSchemaContext() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== DATABASE SCHEMA CONTEXT ===\n\n");
        sb.append("Database: H2 In-Memory (SQL syntax compatible with standard SQL)\n\n");

        try (Connection conn = dataSource.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            List<String> tables = getUserTables(meta);

            sb.append("TABLES (").append(tables.size()).append(" total):\n\n");

            for (String table : tables) {
                appendTableContext(sb, conn, meta, table);
            }

            appendForeignKeys(sb, meta, tables);
            appendRelationshipSummary(sb);

        } catch (SQLException e) {
            log.error("Failed to build schema context", e);
            sb.append("Error reading schema: ").append(e.getMessage());
        }

        String context = sb.toString();
        log.debug("Built schema context ({} chars)", context.length());
        return context;
    }

    private List<String> getUserTables(DatabaseMetaData meta) throws SQLException {
        List<String> tables = new ArrayList<>();
        try (ResultSet rs = meta.getTables(null, "PUBLIC", null, new String[]{"TABLE"})) {
            while (rs.next()) {
                String name = rs.getString("TABLE_NAME");
                // Skip H2 internal tables
                if (!name.startsWith("SYS") && !name.startsWith("INFORMATION")) {
                    tables.add(name);
                }
            }
        }
        return tables;
    }

    private void appendTableContext(StringBuilder sb, Connection conn,
                                    DatabaseMetaData meta, String table) throws SQLException {
        sb.append("──────────────────────────────────────\n");
        sb.append("TABLE: ").append(table).append("\n");

        // Columns
        sb.append("Columns:\n");
        try (ResultSet cols = meta.getColumns(null, "PUBLIC", table, null)) {
            while (cols.next()) {
                String colName  = cols.getString("COLUMN_NAME");
                String colType  = cols.getString("TYPE_NAME");
                String nullable = "YES".equals(cols.getString("IS_NULLABLE")) ? "nullable" : "not null";
                sb.append("  - ").append(colName)
                  .append(" (").append(colType).append(", ").append(nullable).append(")\n");
            }
        }

        // Primary keys
        List<String> pks = new ArrayList<>();
        try (ResultSet pkRs = meta.getPrimaryKeys(null, "PUBLIC", table)) {
            while (pkRs.next()) pks.add(pkRs.getString("COLUMN_NAME"));
        }
        if (!pks.isEmpty()) {
            sb.append("Primary Key: ").append(String.join(", ", pks)).append("\n");
        }

        // Row count
        try (Statement stmt = conn.createStatement();
             ResultSet countRs = stmt.executeQuery("SELECT COUNT(*) FROM " + table)) {
            if (countRs.next()) {
                sb.append("Row count: ").append(countRs.getLong(1)).append("\n");
            }
        } catch (SQLException e) {
            log.warn("Could not get row count for {}", table);
        }

        // Sample rows (up to 3)
        appendSampleRows(sb, conn, table);
        sb.append("\n");
    }

    private void appendSampleRows(StringBuilder sb, Connection conn, String table) throws SQLException {
        sb.append("Sample rows (up to 3):\n");
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT * FROM " + table + " LIMIT 3")) {

            ResultSetMetaData rsmd = rs.getMetaData();
            int colCount = rsmd.getColumnCount();

            // Header
            sb.append("  | ");
            for (int i = 1; i <= colCount; i++) {
                sb.append(rsmd.getColumnName(i)).append(" | ");
            }
            sb.append("\n");

            // Rows
            while (rs.next()) {
                sb.append("  | ");
                for (int i = 1; i <= colCount; i++) {
                    Object val = rs.getObject(i);
                    sb.append(val != null ? val.toString() : "NULL").append(" | ");
                }
                sb.append("\n");
            }
        } catch (SQLException e) {
            sb.append("  (could not fetch sample rows)\n");
        }
    }

    private void appendForeignKeys(StringBuilder sb, DatabaseMetaData meta, List<String> tables) throws SQLException {
        sb.append("──────────────────────────────────────\n");
        sb.append("FOREIGN KEY RELATIONSHIPS:\n");
        for (String table : tables) {
            try (ResultSet fkRs = meta.getImportedKeys(null, "PUBLIC", table)) {
                while (fkRs.next()) {
                    String fkCol   = fkRs.getString("FKCOLUMN_NAME");
                    String pkTable = fkRs.getString("PKTABLE_NAME");
                    String pkCol   = fkRs.getString("PKCOLUMN_NAME");
                    sb.append("  ").append(table).append(".").append(fkCol)
                      .append(" → ").append(pkTable).append(".").append(pkCol).append("\n");
                }
            }
        }
        sb.append("\n");
    }

    private void appendRelationshipSummary(StringBuilder sb) {
        sb.append("──────────────────────────────────────\n");
        sb.append("DOMAIN SUMMARY:\n");
        sb.append("This is an e-commerce database. Key relationships:\n");
        sb.append("  - customers place orders (customers.id → orders.customer_id)\n");
        sb.append("  - orders contain order_items (orders.id → order_items.order_id)\n");
        sb.append("  - order_items reference products (products.id → order_items.product_id)\n");
        sb.append("  - products belong to categories (categories.id → products.category_id)\n");
        sb.append("  - orders have statuses: PROCESSING, SHIPPED, DELIVERED\n");
        sb.append("\n=== END SCHEMA CONTEXT ===\n");
    }
}
