package com.cognizant.insurancenavigator.dto;

public record EmailSummaryPreview(
        String html,
        String plainText,
        String recipient,
        boolean simulated,
        String note
) {
}
