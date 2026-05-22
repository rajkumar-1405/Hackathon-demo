package com.cognizant.insurancenavigator.web;

import com.cognizant.insurancenavigator.dto.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.UUID;

/**
 * Centralised error handling. Error bodies are PHI-scrubbed (rule 1.5): they never
 * echo back the user's input. Stack traces are logged at the controller-advice level
 * only, never returned to the client.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> badRequest(IllegalArgumentException e) {
        String requestId = UUID.randomUUID().toString();
        log.warn("Bad request {}: {}", requestId, e.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("Invalid request.", "BAD_REQUEST", requestId));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> generic(Exception e) {
        String requestId = UUID.randomUUID().toString();
        log.error("Unhandled error {}", requestId, e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("Something went wrong. Please try again.", "INTERNAL_ERROR", requestId));
    }
}
