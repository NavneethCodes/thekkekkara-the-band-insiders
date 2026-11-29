package com.thekkekkara.insiders.identity.domain;

import java.time.LocalDateTime;

public class BandMembership {
    private final Long membershipIdLong;
    private final Long userIdLong;
    private final Long bandIdLong;
    private final Long roleIdLong;
    private final LocalDateTime createdAtLocalDateTime;
    private final LocalDateTime updatedAtLocalDateTime;

    public BandMembership(Long membershipIdLong, Long userIdLong, Long bandIdLong, Long roleIdLong,
            LocalDateTime createdAtLocalDateTime, LocalDateTime updatedAtLocalDateTime) {
        this.membershipIdLong = membershipIdLong;
        this.userIdLong = userIdLong;
        this.bandIdLong = bandIdLong;
        this.roleIdLong = roleIdLong;
        this.createdAtLocalDateTime = createdAtLocalDateTime;
        this.updatedAtLocalDateTime = updatedAtLocalDateTime;
    }

    public Long getMembershipIdLong() {
        return membershipIdLong;
    }

    public Long getUserIdLong() {
        return userIdLong;
    }

    public Long getBandIdLong() {
        return bandIdLong;
    }

    public Long getRoleIdLong() {
        return roleIdLong;
    }

    public LocalDateTime getCreatedAtLocalDateTime() {
        return createdAtLocalDateTime;
    }

    public LocalDateTime getUpdatedAtLocalDateTime() {
        return updatedAtLocalDateTime;
    }

}
