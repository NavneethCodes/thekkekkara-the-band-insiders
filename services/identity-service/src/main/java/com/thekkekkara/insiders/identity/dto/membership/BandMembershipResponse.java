package com.thekkekkara.insiders.identity.dto.membership;

import java.time.LocalDateTime;

public record BandMembershipResponse(
        Long membershipIdLong,
        Long userIdLong,
        Long bandIdLong,
        Long roleIdLong,
        LocalDateTime createdAtLocalDateTime,
        LocalDateTime updatedAtLocalDateTime) {
}
