package com.thekkekkara.insiders.identity.repository.mapper;

import org.springframework.stereotype.Component;

import com.thekkekkara.insiders.identity.domain.BandMembership;
import com.thekkekkara.insiders.identity.domain.User;
import com.thekkekkara.insiders.identity.dto.membership.BandMemberResponse;
import com.thekkekkara.insiders.identity.dto.membership.BandMembershipResponse;
import com.thekkekkara.insiders.identity.entity.BandMembershipEntity;

@Component
public class BandMembershipMapper {

    public BandMemberResponse toMemberResponse(User user) {
        return new BandMemberResponse(user.getUserIdLong(), user.getUsernameString(),
                user.getFirstNameString(), user.getLastNameString());
    }

    public BandMembership toDomain(BandMembershipEntity entity) {
        return new BandMembership(
                entity.getMembershipIdLong(),
                entity.getUserIdLong(),
                entity.getBandIdLong(),
                entity.getRoleIdLong(),
                entity.getCreatedAtLocalDateTime(),
                entity.getUpdatedAtLocalDateTime());
    }

    public BandMembershipEntity toEntity(BandMembership domain) {
        return new BandMembershipEntity(
                domain.getMembershipIdLong(),
                domain.getUserIdLong(),
                domain.getBandIdLong(),
                domain.getRoleIdLong(),
                domain.getCreatedAtLocalDateTime(),
                domain.getUpdatedAtLocalDateTime());
    }

    public BandMembershipResponse toResponse(BandMembership membership) {
        return new BandMembershipResponse(
                membership.getMembershipIdLong(),
                membership.getUserIdLong(),
                membership.getBandIdLong(),
                membership.getRoleIdLong(),
                membership.getCreatedAtLocalDateTime(),
                membership.getUpdatedAtLocalDateTime());
    }
}
