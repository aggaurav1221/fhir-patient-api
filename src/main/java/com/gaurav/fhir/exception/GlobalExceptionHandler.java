package com.gaurav.fhir.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

/**
 * Global exception handler returning FHIR-compatible OperationOutcome-style errors.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(FhirResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(FhirResourceNotFoundException ex) {
        log.warn("Resource not found: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(errorResponse("not-found", ex.getMessage(), 404));
    }

    @ExceptionHandler(FhirValidationException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(FhirValidationException ex) {
        log.warn("FHIR validation error: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(errorResponse("invalid", ex.getMessage(), 422));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneral(Exception ex) {
        log.error("Unexpected error: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(errorResponse("exception", "An unexpected error occurred", 500));
    }

    private Map<String, Object> errorResponse(String code, String message, int status) {
        return Map.of(
                "resourceType", "OperationOutcome",
                "issue", Map.of(
                        "severity", "error",
                        "code", code,
                        "diagnostics", message
                ),
                "timestamp", Instant.now().toString(),
                "status", status
        );
    }
}
