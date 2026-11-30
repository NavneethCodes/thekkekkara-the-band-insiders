package com.thekkekkara.insiders.identity.service.impl;

import java.util.List;
import java.util.Objects;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.thekkekkara.insiders.identity.domain.BandMembership;
import com.thekkekkara.insiders.identity.domain.Role;
import com.thekkekkara.insiders.identity.domain.User;
import com.thekkekkara.insiders.identity.domain.AuditAction;
import com.thekkekkara.insiders.identity.entity.BandMembershipEntity;
import com.thekkekkara.insiders.identity.exception.ResourceNotFoundException;
import com.thekkekkara.insiders.identity.repository.BandMembershipRepository;
import com.thekkekkara.insiders.identity.repository.BandRepository;
import com.thekkekkara.insiders.identity.repository.UserRepository;
import com.thekkekkara.insiders.identity.repository.RoleRepository;
import com.thekkekkara.insiders.identity.repository.mapper.BandMembershipMapper;
import com.thekkekkara.insiders.identity.repository.mapper.UserRowMapper;
import com.thekkekkara.insiders.identity.repository.mapper.RoleRowMapper;
import com.thekkekkara.insiders.identity.service.AuthorizationService;
import com.thekkekkara.insiders.identity.service.BandMembershipService;
import com.thekkekkara.insiders.identity.service.BandService;
import com.thekkekkara.insiders.identity.service.IdentityAuditService;

@Service
public class BandMembershipServiceImpl implements BandMembershipService {

    private static final String OWNER_ROLE = "OWNER";
    private static final String MANAGER_ROLE = "MANAGER";

    private final BandMembershipRepository repository;
    private final BandMembershipMapper mapper;
    private final UserRepository userRepository;
    private final UserRowMapper userMapper;
    private final RoleRepository roleRepository;
    private final RoleRowMapper roleMapper;
    private final BandService bandService;
    private final BandRepository bandRepository;
    private final AuthorizationService authorizationService;
    private final IdentityAuditService auditService;

    public BandMembershipServiceImpl(
            BandMembershipRepository repository,
            BandMembershipMapper mapper,
            UserRepository userRepository,
            UserRowMapper userMapper,
            BandService bandService,
            BandRepository bandRepository,
            RoleRepository roleRepository,
            RoleRowMapper roleMapper,
            AuthorizationService authorizationService,
            IdentityAuditService auditService) {

        this.repository = repository;
        this.mapper = mapper;
        this.userRepository = userRepository;
        this.userMapper = userMapper;
        this.bandService = bandService;
        this.bandRepository = bandRepository;
        this.roleRepository = roleRepository;
        this.roleMapper = roleMapper;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Override
    public boolean isUserMemberOfBand(
            Long userIdLong,
            Long bandIdLong) {

        return this.repository.existsByUserIdAndBandId(
                userIdLong,
                bandIdLong);
    }

    @Override
    public List<User> getBandMembers(
            Long bandIdLong) {

        this.authorizationService.requireBandMembership(bandIdLong);

        this.bandService.getBandById(bandIdLong);

        return this.repository.findByBandId(bandIdLong)
                .stream()
                .map(BandMembershipEntity::getUserIdLong)
                .distinct()
                .map(this::getUserForMembership)
                .toList();
    }

    @Override
    public List<Role> getUserRolesInBand(
            Long userIdLong,
            Long bandIdLong) {

        this.authorizationService.requireBandMembership(bandIdLong);

        this.bandService.getBandById(bandIdLong);
        List<Role> roles = this.findUserRoles(userIdLong, bandIdLong);
        if (roles.isEmpty()) {
            throw new ResourceNotFoundException("Band membership not found.");
        }
        return roles;
    }

    @Override
    public boolean isUserOwnerOfBand(
            Long userIdLong,
            Long bandIdLong) {

        return this.hasRoleInBand(
                userIdLong,
                bandIdLong,
                OWNER_ROLE);
    }

    @Override
    public boolean isUserManagerOfBand(
            Long userIdLong,
            Long bandIdLong) {

        return this.hasRoleInBand(
                userIdLong,
                bandIdLong,
                MANAGER_ROLE);
    }

    @Override
    @Transactional
    public BandMembership addMemberToBand(
            Long userIdLong,
            Long bandIdLong,
            Long roleIdLong) {

        this.lockBandForMembershipManagement(bandIdLong);

        User user = this.getUserForMembership(userIdLong);

        this.authorizationService.requireRoleAssignment(bandIdLong, userIdLong, roleIdLong);

        if (!Boolean.TRUE.equals(user.getEnabledBoolean())
                || !Boolean.FALSE.equals(user.getAccountLockedBoolean())) {

            throw new IllegalArgumentException(
                    "Cannot assign membership to an inactive user.");
        }

        if (this.repository.existsByUserIdAndBandIdAndRoleId(
                userIdLong,
                bandIdLong,
                roleIdLong)) {

            throw new DuplicateKeyException(
                    "User already holds this role within the band.");
        }

        BandMembership membership = new BandMembership(
                null,
                userIdLong,
                bandIdLong,
                roleIdLong,
                null,
                null);

        BandMembershipEntity entity = this.mapper.toEntity(membership);

        BandMembershipEntity savedEntity = this.repository.save(entity);
        this.auditService.record(AuditAction.MEMBERSHIP_ASSIGNED, savedEntity.getMembershipIdLong(), bandIdLong, userIdLong, roleIdLong);

        return this.mapper.toDomain(savedEntity);
    }

    @Override
    @Transactional
    public void removeMembership(
            Long membershipIdLong) {

        this.authorizationService.requireActiveUser();

        BandMembershipEntity membership = this.repository.findByMembershipId(membershipIdLong)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Membership not found."));

        this.lockBandForMembershipManagement(membership.getBandIdLong());
        membership = this.repository.findByMembershipId(membershipIdLong)
                .orElseThrow(() -> new ResourceNotFoundException("Membership not found."));
        this.authorizationService.requireRoleRemoval(membership.getBandIdLong(),
                membership.getUserIdLong(), membership.getRoleIdLong());

        if (!this.repository.deleteByMembershipId(
                membershipIdLong)) {

            throw new ResourceNotFoundException(
                    "Membership not found.");
        }
        this.auditService.record(AuditAction.MEMBERSHIP_REMOVED, membershipIdLong, membership.getBandIdLong(),
                membership.getUserIdLong(), membership.getRoleIdLong());
    }

    @Override
    @Transactional
    public void removeMemberFromBand(
            Long userIdLong,
            Long bandIdLong) {

        this.lockBandForMembershipManagement(bandIdLong);

        List<BandMembershipEntity> memberships = this.repository.findByUserIdAndBandId(
                userIdLong,
                bandIdLong);

        if (memberships.isEmpty()) {

            throw new ResourceNotFoundException(
                    "User is not a member of this band.");
        }

        // Validate every role before deleting any row, so mixed-role users stay protected.
        for (BandMembershipEntity membership : memberships) {
            this.authorizationService.requireRoleRemoval(bandIdLong, userIdLong, membership.getRoleIdLong());
        }

        for (BandMembershipEntity membership : memberships) {

            if (!this.repository.deleteByMembershipId(membership.getMembershipIdLong())) {
                throw new ResourceNotFoundException("Membership not found.");
            }
            this.auditService.record(AuditAction.MEMBERSHIP_REMOVED, membership.getMembershipIdLong(), bandIdLong,
                    userIdLong, membership.getRoleIdLong());
        }
        this.auditService.record(AuditAction.BAND_MEMBER_REMOVED, userIdLong, bandIdLong, userIdLong, null);
    }

    private void lockBandForMembershipManagement(Long bandIdLong) {
        this.authorizationService.requireMembershipManagement(bandIdLong);
        if (!this.bandRepository.lockById(bandIdLong)) {
            throw new ResourceNotFoundException("Band not found.");
        }
        // Re-evaluate after waiting on a concurrent mutation of this band's roles/memberships.
        this.authorizationService.requireMembershipManagement(bandIdLong);
    }

    private List<Role> findUserRoles(
            Long userIdLong,
            Long bandIdLong) {

        return this.repository.findByUserIdAndBandId(
                userIdLong,
                bandIdLong)
                .stream()
                .map(membership -> this.getRoleWithinBand(
                        membership.getRoleIdLong(),
                        bandIdLong))
                .toList();
    }

    private boolean hasRoleInBand(
            Long userIdLong,
            Long bandIdLong,
            String roleNameString) {

        return this.findUserRoles(userIdLong, bandIdLong)
                .stream()
                .anyMatch(role -> roleNameString.equals(
                        role.getRoleNameString()));
    }

    private Role getRoleWithinBand(
            Long roleIdLong,
            Long bandIdLong) {

        return this.roleRepository.findById(roleIdLong)
                .filter(role -> Objects.equals(
                        role.getBandIdLong(),
                        bandIdLong))
                .map(this.roleMapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Role not found within the requested band."));
    }

    private User getUserForMembership(Long userIdLong) {
        return this.userRepository.findById(userIdLong)
                .map(this.userMapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }
}
