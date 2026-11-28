package com.library.util;

import java.util.regex.Pattern;

/**
 * Central input validation helpers shared across models, services, and UI dialogs.
 */
public final class ValidationUtil {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^[0-9+\\-() ]{7,20}$");
    private static final Pattern ISBN_PATTERN =
            Pattern.compile("^[0-9Xx\\-]{10,20}$");

    private ValidationUtil() {
    }

    public static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new LibraryException(fieldName + " cannot be empty.");
        }
        return value.trim();
    }

    public static int requireNonNegative(int value, String fieldName) {
        if (value < 0) {
            throw new LibraryException(fieldName + " cannot be negative.");
        }
        return value;
    }

    public static int requirePositive(int value, String fieldName) {
        if (value <= 0) {
            throw new LibraryException(fieldName + " must be greater than zero.");
        }
        return value;
    }

    public static String requireValidEmail(String email) {
        String trimmed = requireNonBlank(email, "Email");
        if (!EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new LibraryException("Please enter a valid email address.");
        }
        return trimmed;
    }

    public static String requireValidPhone(String phone) {
        String trimmed = requireNonBlank(phone, "Phone number");
        if (!PHONE_PATTERN.matcher(trimmed).matches()) {
            throw new LibraryException("Phone number must be 7 to 20 valid digits/symbols.");
        }
        return trimmed;
    }

    public static String requireValidIsbn(String isbn) {
        String trimmed = requireNonBlank(isbn, "ISBN");
        if (!ISBN_PATTERN.matcher(trimmed).matches()) {
            throw new LibraryException("ISBN must be 10 to 20 characters (digits, hyphens, or X).");
        }
        return trimmed.toUpperCase();
    }
}
