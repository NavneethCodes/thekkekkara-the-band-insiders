package com.thekkekkara.insiders.identity.dto.user;

import jakarta.validation.constraints.NotNull;

public record UpdateAccountStatusRequest(
        @NotNull Boolean enabledBoolean,
        @NotNull Boolean accountLockedBoolean) {
}
