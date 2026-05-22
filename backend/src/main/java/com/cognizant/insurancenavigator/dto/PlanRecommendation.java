package com.cognizant.insurancenavigator.dto;

import lombok.Builder;

import java.util.List;

@Builder
public record PlanRecommendation(
        int rank,
        String planName,
        String insurer,
        long annualPremiumInr,
        String annualPremiumFormatted,
        long sumInsuredInr,
        String sumInsuredFormatted,
        List<String> keyFeatures,
        String justification
) {
}
