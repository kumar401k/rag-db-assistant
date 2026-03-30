package com.rag.assistant.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

/**
 * SqlExecutionService
 *
 * Safely executes a SQL SELECT query against the H2 database and
 * returns the result as a structured list of maps (column -> value).
 *
 * Safety measures:
 *  - Only SELECT statements are permitted (validated before execution)
 *  - Results are capped at maxRows
 *  - All values are converted to safe Java types for JSON serialisation
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SqlExecutionService {

    private final DataSource dataSource;

    /**
     * Execute a SQL SELECT and return columns + rows.
     *
     * @param sql     the SQL to execute (must be a SELECT)
     * @param maxRows maximum number of rows to return
     * @return ExecutionResult containing columns and row data
     */
    public ExecutionResult execute(String sql, int maxRows) {
        validateSelectOnly(sql);

        List<String> columns = new ArrayList<>();
        List<Map<String, Object>> rows = new ArrayList<>();

        long start = System.currentTimeMillis();

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setMaxRows(maxRows);

            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData meta = rs.getMetaData();
                int colCount = meta.getColumnCount();

                for (int i = 1; i <= colCount; i++) {
                    columns.add(meta.getColumnLabel(i));
                }

                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= colCount; i++) {
                        row.put(meta.getColumnLabel(i), sanitize(rs.getObject(i)));
                    }
                    rows.add(row);
                }
            }

        } catch (SQLException e) {
            log.error("SQL execution failed: {}", sql, e);
            throw new SqlExecutionException("SQL execution failed: " + e.getMessage(), sql);
        }

        long elapsed = System.currentTimeMillis() - start;
        log.debug("Query executed in {}ms, returned {} rows", elapsed, rows.size());

        return new ExecutionResult(columns, rows, elapsed);
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private void validateSelectOnly(String sql) {
        String upper = sql.trim().toUpperCase();
        if (!upper.startsWith("SELECT") && !upper.startsWith("WITH")) {
            throw new SecurityException(
                "Only SELECT queries are permitted. Got: " + upper.substring(0, Math.min(20, upper.length()))
            );
        }
        // Disallow any write/DDL keywords anywhere in the statement
        List<String> forbidden = List.of("INSERT", "UPDATE", "DELETE", "DROP", "CREATE",
                                          "ALTER", "TRUNCATE", "EXEC", "EXECUTE");
        for (String kw : forbidden) {
            if (upper.contains(kw)) {
                throw new SecurityException("Forbidden keyword detected in SQL: " + kw);
            }
        }
    }

    /**
     * Convert JDBC types to JSON-safe Java types.
     */
    private Object sanitize(Object value) {
        if (value == null) return null;
        if (value instanceof java.sql.Date d)      return d.toString();
        if (value instanceof java.sql.Timestamp ts) return ts.toString();
        if (value instanceof java.sql.Time t)      return t.toString();
        if (value instanceof java.math.BigDecimal bd) return bd;
        return value;
    }

    // ─── Result + Exception types ─────────────────────────────────────────────

    public record ExecutionResult(
            List<String> columns,
            List<Map<String, Object>> rows,
            long executionTimeMs
    ) {}

    public static class SqlExecutionException extends RuntimeException {
        private final String sql;
        public SqlExecutionException(String message, String sql) {
            super(message);
            this.sql = sql;
        }
        public String getSql() { return sql; }
    }
}
