package com.learne.backend.domain.auth;

import com.learne.backend.shared.api.ApiException;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;

/** Shared identity rules for accounts created or corrected by staff. */
public final class AccountIdentityRules {

    private static final int MAX_LENGTH = 255;
    private static final Pattern EMAIL_SHAPE = Pattern.compile("^[^\\s@<>]+@[^\\s@<>]+\\.[^\\s@<>]+$");

    private AccountIdentityRules() {
    }

    /** Trims and validates a display name; ISO control characters are rejected before trimming. */
    public static String requireFullName(String value) {
        if (value == null || hasIsoControl(value)) throw invalidFullName();
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_LENGTH) throw invalidFullName();
        return trimmed;
    }

    /** Trims/lowercases and validates an email with the mail-codec shape contract. */
    public static String requireEmail(String value) {
        if (value == null || hasIsoControl(value)) throw invalidEmail();
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.length() > MAX_LENGTH
                || !EMAIL_SHAPE.matcher(normalized).matches()) {
            throw invalidEmail();
        }
        return normalized;
    }

    private static boolean hasIsoControl(String value) {
        return value.chars().anyMatch(Character::isISOControl);
    }

    private static ApiException invalidFullName() {
        return new ApiException(HttpStatus.BAD_REQUEST, "Invalid full name.");
    }

    private static ApiException invalidEmail() {
        return new ApiException(HttpStatus.BAD_REQUEST, "Invalid email.");
    }
}
