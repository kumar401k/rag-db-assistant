package com.rag.assistant.model;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for QueryRequest (validation, constructors, default maxRows).
 */
class QueryRequestTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    // ── Constructor / default values ───────────────────────────────────────────

    @Test
    void noArgsConstructor_maxRowsDefaultIs50() {
        QueryRequest req = new QueryRequest();
        assertThat(req.getMaxRows()).isEqualTo(50);
    }

    @Test
    void allArgsConstructor_setsQueryAndMaxRows() {
        QueryRequest req = new QueryRequest("show customers", 10);
        assertThat(req.getQuery()).isEqualTo("show customers");
        assertThat(req.getMaxRows()).isEqualTo(10);
    }

    @Test
    void setters_updateFields() {
        QueryRequest req = new QueryRequest();
        req.setQuery("find orders");
        req.setMaxRows(25);

        assertThat(req.getQuery()).isEqualTo("find orders");
        assertThat(req.getMaxRows()).isEqualTo(25);
    }

    // ── Bean validation ────────────────────────────────────────────────────────

    @Test
    void validation_validQuery_noViolations() {
        QueryRequest req = new QueryRequest("show all customers", 10);
        Set<ConstraintViolation<QueryRequest>> violations = validator.validate(req);
        assertThat(violations).isEmpty();
    }

    @Test
    void validation_blankQuery_producesViolation() {
        QueryRequest req = new QueryRequest("", 10);
        Set<ConstraintViolation<QueryRequest>> violations = validator.validate(req);
        assertThat(violations).isNotEmpty();
        assertThat(violations.iterator().next().getMessage())
                .isEqualTo("Query must not be blank");
    }

    @Test
    void validation_whitespaceOnlyQuery_producesViolation() {
        QueryRequest req = new QueryRequest("   ", 10);
        Set<ConstraintViolation<QueryRequest>> violations = validator.validate(req);
        assertThat(violations).isNotEmpty();
    }

    @Test
    void validation_nullQuery_producesViolation() {
        QueryRequest req = new QueryRequest();
        req.setQuery(null);
        Set<ConstraintViolation<QueryRequest>> violations = validator.validate(req);
        assertThat(violations).isNotEmpty();
    }
}
