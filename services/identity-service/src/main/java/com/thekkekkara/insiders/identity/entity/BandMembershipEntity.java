package com.thekkekkara.insiders.identity.entity;

import java.time.LocalDateTime;

public class BandMembershipEntity {

    private Long membershipIdLong;
    private Long userIdLong;
    private Long bandIdLong;
    private Long roleIdLong;
    private LocalDateTime createdAtLocalDateTime;
    private LocalDateTime updatedAtLocalDateTime;

    public BandMembershipEntity() {
    }

    public BandMembershipEntity(Long membershipIdLong, Long userIdLong, Long bandIdLong, Long roleIdLong,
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

    public void setMembershipIdLong(Long membershipIdLong) {
        this.membershipIdLong = membershipIdLong;
    }

    public Long getUserIdLong() {
        return userIdLong;
    }

    public void setUserIdLong(Long userIdLong) {
        this.userIdLong = userIdLong;
    }

    public Long getBandIdLong() {
        return bandIdLong;
    }

    public void setBandIdLong(Long bandIdLong) {
        this.bandIdLong = bandIdLong;
    }

    public Long getRoleIdLong() {
        return roleIdLong;
    }

    public void setRoleIdLong(Long roleIdLong) {
        this.roleIdLong = roleIdLong;
    }

    public LocalDateTime getCreatedAtLocalDateTime() {
        return createdAtLocalDateTime;
    }

    public void setCreatedAtLocalDateTime(LocalDateTime createdAtLocalDateTime) {
        this.createdAtLocalDateTime = createdAtLocalDateTime;
    }

    public LocalDateTime getUpdatedAtLocalDateTime() {
        return updatedAtLocalDateTime;
    }

    public void setUpdatedAtLocalDateTime(LocalDateTime updatedAtLocalDateTime) {
        this.updatedAtLocalDateTime = updatedAtLocalDateTime;
    }

}
