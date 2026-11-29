package com.thekkekkara.insiders.identity.dto.membership;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateBandMembershipRequest(
        @NotNull @Positive Long userIdLong,
        @NotNull @Positive Long roleIdLong) {
}
