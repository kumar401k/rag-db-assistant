package com.rag.assistant.controller;

import com.rag.assistant.model.QueryResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<QueryResponse> handleValidation(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));
        return ResponseEntity.badRequest().body(
                QueryResponse.builder()
                        .error("Validation failed: " + msg)
                        .suggestion("Provide a non-empty 'query' field in the request body.")
                        .build()
        );
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<QueryResponse> handleSecurity(SecurityException ex) {
        log.warn("Security exception: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                QueryResponse.builder()
                        .error(ex.getMessage())
                        .suggestion("Only SELECT queries are allowed.")
                        .build()
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<QueryResponse> handleGeneral(Exception ex) {
        log.error("Unhandled exception", ex);
        return ResponseEntity.internalServerError().body(
                QueryResponse.builder()
                        .error("Internal server error: " + ex.getMessage())
                        .suggestion("Check application logs for details.")
                        .build()
        );
    }
}
