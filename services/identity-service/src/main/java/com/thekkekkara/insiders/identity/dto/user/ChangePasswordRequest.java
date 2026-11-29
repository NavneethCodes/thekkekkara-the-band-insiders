package com.thekkekkara.insiders.identity.dto.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank @Size(max = 72) String currentPasswordString,
        @NotBlank @Size(min = 15, max = 72) String newPasswordString) {

    @Override public String toString() { return "ChangePasswordRequest[redacted]"; }
}
