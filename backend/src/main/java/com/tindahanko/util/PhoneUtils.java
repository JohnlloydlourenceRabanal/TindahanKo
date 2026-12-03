package com.tindahanko.util;

public final class PhoneUtils {

    private static final String PH_MOBILE_REGEX = "^(09|\\+639)\\d{9}$";

    private PhoneUtils() {}

    public static boolean isValidPhilippineMobile(String mobile) {
        if (mobile == null) return false;
        String clean = mobile.trim().replaceAll("[\\s\\-\\(\\)]", "");
        return clean.matches(PH_MOBILE_REGEX);
    }

    /**
     * Normalizes Philippine mobile numbers (+639XXXXXXXXX or 09XXXXXXXXX) to 11-digit 09XXXXXXXXX format.
     */
    public static String normalizePhilippineMobile(String mobile) {
        if (mobile == null) {
            throw new IllegalArgumentException("Philippine mobile number is required.");
        }
        String clean = mobile.trim().replaceAll("[\\s\\-\\(\\)]", "");
        if (!clean.matches(PH_MOBILE_REGEX)) {
            throw new IllegalArgumentException("Mobile number must be a valid 11-digit Philippine number (e.g., 09171234567 or +639171234567).");
        }
        if (clean.startsWith("+63")) {
            return "0" + clean.substring(3);
        }
        return clean;
    }
}
