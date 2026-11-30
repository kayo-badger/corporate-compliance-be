package com.fw.finora.helper.util;

import com.fw.finora.exception.CustomApiException;

import java.security.SecureRandom;

public class PasswordGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final String LOWER = "abcdefghijklmnopqrstuvwxyz";
    private static final String UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String DIGITS = "0123456789";
    private static final String SYMBOLS = "!@#$%^&*()";
    private static final String ALL_CHARS = LOWER + UPPER + DIGITS + SYMBOLS;

    private static final int DEFAULT_LENGTH = 8;

    private PasswordGenerator() {}

    public static String generateRandomPassword() {
        return generateRandomPassword(DEFAULT_LENGTH);
    }

    public static String generateRandomPassword(int length) {
        if (length < 8) throw new CustomApiException("length must be >= 8");

        StringBuilder password = new StringBuilder(length);
        password.append(LOWER.charAt(RANDOM.nextInt(LOWER.length())));
        password.append(UPPER.charAt(RANDOM.nextInt(UPPER.length())));
        password.append(DIGITS.charAt(RANDOM.nextInt(DIGITS.length())));
        password.append(SYMBOLS.charAt(RANDOM.nextInt(SYMBOLS.length())));

        for (int i = 4; i < length; i++) {
            password.append(ALL_CHARS.charAt(RANDOM.nextInt(ALL_CHARS.length())));
        }
        return shuffle(password.toString());
    }

    private static String shuffle(String input) {
        char[] chars = input.toCharArray();
        for (int i = chars.length - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            char temp = chars[i];
            chars[i] = chars[j];
            chars[j] = temp;
        }
        return new String(chars);
    }
}
