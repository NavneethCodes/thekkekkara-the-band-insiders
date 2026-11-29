package com.thekkekkara.insiders.identity.controller.v1;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.thekkekkara.insiders.identity.domain.BandMembership;
import com.thekkekkara.insiders.identity.dto.membership.BandMembershipResponse;
import com.thekkekkara.insiders.identity.dto.membership.BandMemberResponse;
import com.thekkekkara.insiders.identity.dto.membership.CreateBandMembershipRequest;
import com.thekkekkara.insiders.identity.dto.role.RoleResponse;
import com.thekkekkara.insiders.identity.repository.mapper.BandMembershipMapper;
import com.thekkekkara.insiders.identity.repository.mapper.RoleRowMapper;
import com.thekkekkara.insiders.identity.service.BandMembershipService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

@RestController
@RequestMapping("/api/v1")
public class BandMembershipController {

    private final BandMembershipService service;
    private final BandMembershipMapper membershipMapper;
    private final RoleRowMapper roleMapper;

    public BandMembershipController(
            BandMembershipService service,
            BandMembershipMapper membershipMapper,
            RoleRowMapper roleMapper) {
        this.service = service;
        this.membershipMapper = membershipMapper;
        this.roleMapper = roleMapper;
    }

    @PostMapping("/bands/{bandIdLong}/memberships")
    public ResponseEntity<BandMembershipResponse> addMemberToBand(
            @PathVariable @Positive Long bandIdLong,
            @Valid @RequestBody CreateBandMembershipRequest request) {

        BandMembership membership = this.service.addMemberToBand(
                request.userIdLong(),
                bandIdLong,
                request.roleIdLong());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(this.membershipMapper.toResponse(membership));
    }

    @GetMapping("/bands/{bandIdLong}/members")
    public ResponseEntity<List<BandMemberResponse>> getBandMembers(
            @PathVariable @Positive Long bandIdLong) {

        List<BandMemberResponse> response = this.service.getBandMembers(
                bandIdLong)
                .stream()
                .map(this.membershipMapper::toMemberResponse)
                .toList();

        return ResponseEntity.ok(response);
    }

    @GetMapping("/bands/{bandIdLong}/members/{userIdLong}/roles")
    public ResponseEntity<List<RoleResponse>> getUserRolesInBand(
            @PathVariable @Positive Long bandIdLong,
            @PathVariable @Positive Long userIdLong) {

        List<RoleResponse> response = this.service.getUserRolesInBand(
                userIdLong,
                bandIdLong)
                .stream()
                .map(this.roleMapper::toResponse)
                .toList();

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/memberships/{membershipIdLong}")
    public ResponseEntity<Void> removeMembership(
            @PathVariable @Positive Long membershipIdLong) {

        this.service.removeMembership(
                membershipIdLong);

        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/bands/{bandIdLong}/members/{userIdLong}")
    public ResponseEntity<Void> removeMemberFromBand(
            @PathVariable @Positive Long bandIdLong,
            @PathVariable @Positive Long userIdLong) {

        this.service.removeMemberFromBand(
                userIdLong,
                bandIdLong);

        return ResponseEntity.noContent().build();
    }

}
