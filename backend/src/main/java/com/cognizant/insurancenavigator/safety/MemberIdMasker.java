package com.cognizant.insurancenavigator.safety;

/**
 * Masks a Member ID for display. The raw ID never leaves the server unmasked (rule 1.5).
 *   MID-ACTIVE-001  ->  MID-•••-001
 */
public final class MemberIdMasker {

    private MemberIdMasker() {
    }

    public static String mask(String memberId) {
        if (memberId == null || memberId.isBlank()) {
            return "";
        }
        String[] parts = memberId.split("-");
        if (parts.length < 3) {
            return "•••";
        }
        return parts[0] + "-•••-" + parts[parts.length - 1];
    }
}
