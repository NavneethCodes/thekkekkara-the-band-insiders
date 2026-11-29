package com.thekkekkara.insiders.identity.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 100) String usernameString,

        @NotBlank @Size(max = 72) String passwordString) {

    @Override public String toString() { return "LoginRequest[redacted]"; }

}
