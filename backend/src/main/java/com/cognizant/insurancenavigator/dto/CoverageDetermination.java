package com.cognizant.insurancenavigator.dto;

import lombok.Builder;

@Builder
public record CoverageDetermination(
        String treatment,
        boolean covered,
        Long subLimitInr,
        String subLimitFormatted,
        boolean preAuthRequired,
        Integer preAuthLeadHours,
        int waitingPeriodMonths,
        boolean waitingPeriodCleared,
        boolean networkOnly,
        String inNetworkNote,
        String outOfNetworkNote
) {
}
