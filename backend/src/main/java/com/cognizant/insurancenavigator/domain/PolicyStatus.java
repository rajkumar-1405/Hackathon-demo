package com.cognizant.insurancenavigator.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public enum PolicyStatus {
    ACTIVE,
    NEAR_EXPIRY,
    EXPIRED,
    NOT_FOUND;

    public static PolicyStatus of(LocalDate validityEnd, LocalDate today) {
        if (today.isAfter(validityEnd)) {
            return EXPIRED;
        }
        long daysToExpiry = ChronoUnit.DAYS.between(today, validityEnd);
        if (daysToExpiry <= 30) {
            return NEAR_EXPIRY;
        }
        return ACTIVE;
    }
}
