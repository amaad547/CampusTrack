package com.campustrack.app.domain.usecase;

import androidx.annotation.Nullable;

import java.util.regex.Pattern;

/**
 * Pure-Java validation helpers for student profile onboarding and editing.
 */
public final class ProfileValidator {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private ProfileValidator() {
    }

    public static boolean isRequiredValid(@Nullable String value) {
        return value != null && !value.trim().isEmpty();
    }

    /**
     * Optional email: empty/null is valid; non-empty must match standard email syntax.
     */
    public static boolean isOptionalEmailValid(@Nullable String email) {
        if (email == null || email.trim().isEmpty()) {
            return true;
        }
        return EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    /**
     * Returns the first name token for friendly dashboard greetings.
     */
    public static String extractFirstName(@Nullable String fullName) {
        if (fullName == null) {
            return "";
        }
        String trimmed = fullName.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }
}
