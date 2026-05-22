package com.cognizant.insurancenavigator.dto;

import lombok.Builder;

import java.util.List;

@Builder
public record RenewalAlertCard(
        String urgency,
        Long daysSinceExpiry,
        Long daysToExpiry,
        List<String> gapConsequences,
        List<String> renewalSteps,
        int gracePeriodDays,
        String renewalPortalUrl
) {
}
