package com.thekkekkara.insiders.identity.bootstrap;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record BootstrapAdminDetails(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{3,100}") String username,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName) {

    void validate() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            if (!factory.getValidator().validate(this).isEmpty()
                    || firstName.chars().anyMatch(Character::isISOControl)
                    || lastName.chars().anyMatch(Character::isISOControl)
                    || email.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Invalid administrator profile details.");
            }
        }
    }

    static void validatePassword(char[] password, char[] confirmation) {
        if (password == null || confirmation == null || !Arrays.equals(password, confirmation)
                || Character.codePointCount(password, 0, password.length) < 15) {
            throw new IllegalArgumentException("Password must match and contain at least 15 characters.");
        }
        boolean nonWhitespace = false;
        for (char character : password) {
            if (character == '\0') throw new IllegalArgumentException("Invalid password.");
            if (!Character.isWhitespace(character)) nonWhitespace = true;
        }
        if (!nonWhitespace) throw new IllegalArgumentException("Password cannot be blank.");

        ByteBuffer encoded = null;
        try {
            encoded = StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap(password));
            if (encoded.remaining() > 72) {
                throw new IllegalArgumentException("Password exceeds BCrypt's 72-byte UTF-8 limit.");
            }
        } catch (CharacterCodingException exception) {
            throw new IllegalArgumentException("Invalid password encoding.");
        } finally {
            if (encoded != null && encoded.hasArray()) Arrays.fill(encoded.array(), (byte) 0);
        }
    }
}
