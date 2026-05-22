package com.cognizant.insurancenavigator.dto;

/**
 * PHI-scrubbed error body (rule 1.5). Never echo user input back.
 */
public record ErrorResponse(String error, String code, String requestId) {
}
