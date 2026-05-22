package com.cognizant.insurancenavigator.dto;

import com.cognizant.insurancenavigator.domain.PolicyStatus;
import lombok.Builder;

import java.time.LocalDate;
import java.util.List;

@Builder
public record PolicySummaryCard(
        String memberIdMasked,
        String planName,
        String insurer,
        long sumInsuredInr,
        String sumInsuredFormatted,
        LocalDate validityStart,
        LocalDate validityEnd,
        Long daysToExpiry,
        Long daysSinceExpiry,
        long premiumInr,
        String premiumFormatted,
        int networkHospitalsCount,
        List<String> coveredCategories,
        int gracePeriodDays,
        String renewalPortalUrl,
        PolicyStatus status
) {
}
