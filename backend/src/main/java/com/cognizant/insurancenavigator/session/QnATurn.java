package com.cognizant.insurancenavigator.session;

import com.cognizant.insurancenavigator.orchestrator.Intent;

import java.time.Instant;

public record QnATurn(
        Instant at,
        String userMessage,
        String agentSummaryText,
        Object structuredCard,
        Intent intent
) {
}
