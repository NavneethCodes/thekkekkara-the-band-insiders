package com.thekkekkara.insiders.identity.config;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Shared policy for newly created credentials; existing passwords remain valid for login. */
public final class PasswordPolicy {
    private PasswordPolicy() { }

    public static void validateNewPassword(String password) {
        if (password == null || password.isBlank() || password.indexOf('\0') >= 0
                || password.codePointCount(0, password.length()) < 15
                || !StandardCharsets.UTF_8.newEncoder().canEncode(password)) {
            throw new IllegalArgumentException("Password must contain at least 15 characters.");
        }

        byte[] encoded = password.getBytes(StandardCharsets.UTF_8);
        try {
            if (encoded.length > 72) {
                throw new IllegalArgumentException("Password exceeds BCrypt's supported length.");
            }
        } finally {
            Arrays.fill(encoded, (byte) 0);
        }
    }

    public static boolean isValidLoginPassword(String password) {
        if (password == null || password.isBlank() || password.indexOf('\0') >= 0
                || password.length() > 72 || !StandardCharsets.UTF_8.newEncoder().canEncode(password)) return false;
        byte[] encoded = password.getBytes(StandardCharsets.UTF_8);
        try { return encoded.length <= 72; }
        finally { Arrays.fill(encoded, (byte) 0); }
    }
}
