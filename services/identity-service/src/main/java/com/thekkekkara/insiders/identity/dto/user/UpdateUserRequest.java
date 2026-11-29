package com.thekkekkara.insiders.identity.dto.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Profile fields only. Passwords, account status and administrative privileges are not writable here. */
public record UpdateUserRequest(
        @NotBlank @Size(max = 100) String usernameString,
        @NotBlank @Email @Size(max = 255) String emailString,
        @NotBlank @Size(max = 100) String firstNameString,
        @NotBlank @Size(max = 100) String lastNameString) {
}
