package com.fw.finora.helper.util;

import com.fw.finora.exception.CustomApiException;

public class PasswordValidator {

    private static final String UPPERCASE = ".*[A-Z].*";
    private static final String LOWERCASE = ".*[a-z].*";
    private static final String numbers = ".*[0-9].*";
    private static final String SPECIAL = ".*[!@#$%^&*()_+\\-=\\[\\]{}|;:,.<>?].*";
    private static final String NO_SPACES = "^\\S+$";

    public static void validatePassword(String password) {
        if (password == null || password.isEmpty()) {
            throw new CustomApiException("Password cannot be empty");
        }

        if (password.length() < 8) {
            throw new CustomApiException("Password must be at least 8 characters long and contain at least one upper, one lower, one number and one special character.");
        }

        if (password.length() > 32) {
            throw new CustomApiException("Password cannot exceed 32 characters and must contain at least one uppercase letter, one lowercase letter, one number, and one special character.");
        }

        if (!password.matches(UPPERCASE) || !password.matches(LOWERCASE) || !password.matches(numbers) || !password.matches(SPECIAL)) {
            throw new CustomApiException("Password must contain at least one uppercase letter, one lowercase letter, one number, and one special character.");
        }
    }
}
