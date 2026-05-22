package com.cognizant.insurancenavigator.format;

/**
 * Indian numbering formatter (rule 2.1).
 *   500000   -> "₹5,00,000 (5 lakh)"
 *   10000000 -> "₹1,00,00,000 (1 crore)"
 *   14500    -> "₹14,500"
 *   0        -> "₹0"
 */
public final class InrFormatter {

    private static final String RUPEE = "₹";
    private static final long LAKH = 100_000L;
    private static final long CRORE = 10_000_000L;

    private InrFormatter() {
    }

    public static String format(long amount) {
        String grouped = indianGroup(amount);
        String suffix = lakhCroreSuffix(amount);
        if (suffix == null) {
            return RUPEE + grouped;
        }
        return RUPEE + grouped + " (" + suffix + ")";
    }

    public static String formatNullable(Long amount) {
        if (amount == null) return "Up to full sum insured";
        return format(amount);
    }

    private static String indianGroup(long amount) {
        if (amount < 0) {
            return "-" + indianGroup(-amount);
        }
        String s = Long.toString(amount);
        int n = s.length();
        if (n <= 3) {
            return s;
        }
        String last3 = s.substring(n - 3);
        String rest = s.substring(0, n - 3);
        StringBuilder restGrouped = new StringBuilder();
        for (int i = rest.length(); i > 0; i -= 2) {
            int start = Math.max(0, i - 2);
            if (restGrouped.length() > 0) {
                restGrouped.insert(0, ",");
            }
            restGrouped.insert(0, rest, start, i);
        }
        return restGrouped + "," + last3;
    }

    private static String lakhCroreSuffix(long amount) {
        if (amount < LAKH) {
            return null;
        }
        if (amount < CRORE) {
            double lakhs = amount / (double) LAKH;
            return trimTrailingZeros(lakhs) + " lakh";
        }
        double crores = amount / (double) CRORE;
        return trimTrailingZeros(crores) + " crore";
    }

    private static String trimTrailingZeros(double value) {
        if (value == Math.floor(value)) {
            return Long.toString((long) value);
        }
        String s = String.format(java.util.Locale.ROOT, "%.2f", value);
        if (s.endsWith("0")) {
            s = s.substring(0, s.length() - 1);
        }
        if (s.endsWith(".")) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }
}
