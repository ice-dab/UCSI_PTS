package org.ucsiUni.shared;

import java.util.regex.Pattern;

/**
 * Validator utility for common input checks.
 */
public final class Validator {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "^(\\+?6?0)?[0-9-]{7,12}$");

    private Validator() {
        // prevent instantiation
    }

    /**
     * Checks if the given string is a valid email address.
     */
    public static boolean isValidEmail(String email) {
        if (email == null) {
            return false;
        }
        return EMAIL_PATTERN.matcher(email).matches();
    }

    /**
     * Checks if the given string is a valid phone number.
     */
    public static boolean isValidPhone(String phone) {
        if (phone == null) {
            return false;
        }
        return PHONE_PATTERN.matcher(phone).matches();
    }

    /**
     * Checks if the given string is non-blank (not null, not empty, not only spaces).
     */
    public static boolean nonBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }
}