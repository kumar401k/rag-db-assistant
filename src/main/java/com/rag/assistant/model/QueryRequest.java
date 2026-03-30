package com.rag.assistant.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import jakarta.validation.constraints.NotBlank;

/**
 * Inbound request from the user
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class QueryRequest {

    @NotBlank(message = "Query must not be blank")
    private String query;

    /** Optional: limit how many rows are returned (default 50) */
    private int maxRows = 50;
}

