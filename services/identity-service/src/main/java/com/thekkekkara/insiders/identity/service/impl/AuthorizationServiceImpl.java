package com.thekkekkara.insiders.identity.service.impl;

import java.util.Objects;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import com.thekkekkara.insiders.identity.entity.RoleEntity;
import com.thekkekkara.insiders.identity.domain.BandRoleTier;
import com.thekkekkara.insiders.identity.domain.UserSecurityState;
import com.thekkekkara.insiders.identity.config.JwtTokenVersion;
import com.thekkekkara.insiders.identity.exception.ResourceNotFoundException;
import com.thekkekkara.insiders.identity.repository.BandMembershipRepository;
import com.thekkekkara.insiders.identity.repository.RoleRepository;
import com.thekkekkara.insiders.identity.repository.UserRepository;
import com.thekkekkara.insiders.identity.service.AuthorizationService;

@Service
public class AuthorizationServiceImpl implements AuthorizationService {
    private static final String OWNER_ROLE = "OWNER";
    private static final String MANAGER_ROLE = "MANAGER";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final BandMembershipRepository membershipRepository;

    public AuthorizationServiceImpl(
            UserRepository userRepository,
            RoleRepository roleRepository,
            BandMembershipRepository membershipRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.membershipRepository = membershipRepository;
    }

    @Override
    public Long getAuthenticatedUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)
                || !authentication.isAuthenticated()) {
            throw new AuthenticationCredentialsNotFoundException("Authentication is required.");
        }

        try {
            Long userIdLong = Long.valueOf(jwtAuthentication.getToken().getSubject());
            if (userIdLong <= 0) {
                throw new NumberFormatException("Invalid user ID.");
            }
            return userIdLong;
        } catch (NumberFormatException exception) {
            throw new AuthenticationCredentialsNotFoundException("Invalid authentication subject.");
        }
    }

    @Override
    public void requireActiveUser() {
        this.getActiveActor();
    }

    @Override
    public void requirePlatformAdmin() {
        if (!this.getActiveActor().platformAdminBoolean()) {
            throw new AccessDeniedException("Platform administrator access is required.");
        }
    }

    @Override
    public void requireSelfOrPlatformAdmin(Long targetUserIdLong) {
        Actor actor = this.getActiveActor();
        if (!actor.platformAdminBoolean() && !Objects.equals(actor.userIdLong(), targetUserIdLong)) {
            throw new AccessDeniedException("You do not have permission to access this user.");
        }
    }

    @Override
    public void requireBandMembership(Long bandIdLong) {
        Actor actor = this.getActiveActor();
        this.validateBandId(bandIdLong);
        if (!actor.platformAdminBoolean() && !this.membershipRepository.existsByUserIdAndBandId(
                actor.userIdLong(), bandIdLong)) {
            throw new AccessDeniedException("You do not have access to this band.");
        }
    }

    @Override
    public void requireBandOwner(Long bandIdLong) {
        Actor actor = this.getActiveActor();
        this.validateBandId(bandIdLong);
        if (!actor.platformAdminBoolean() && !this.hasRoleInBand(actor.userIdLong(), bandIdLong, OWNER_ROLE)) {
            throw new AccessDeniedException("Band owner access is required.");
        }
    }

    @Override
    public void requireBandOwnerOrManager(Long bandIdLong) {
        Actor actor = this.getActiveActor();
        this.validateBandId(bandIdLong);
        if (!actor.platformAdminBoolean()
                && !this.hasRoleInBand(actor.userIdLong(), bandIdLong, OWNER_ROLE)
                && !this.hasRoleInBand(actor.userIdLong(), bandIdLong, MANAGER_ROLE)) {
            throw new AccessDeniedException("Band owner or manager access is required.");
        }
    }

    @Override
    public void requireMembershipManagement(Long bandIdLong) {
        this.requireBandOwnerOrManager(bandIdLong);
    }

    @Override
    public void requireRoleAssignment(Long bandIdLong, Long targetUserIdLong, Long roleIdLong) {
        this.requireRoleMutation(bandIdLong, targetUserIdLong, roleIdLong, false);
    }

    @Override
    public void requireRoleRemoval(Long bandIdLong, Long targetUserIdLong, Long roleIdLong) {
        this.requireRoleMutation(bandIdLong, targetUserIdLong, roleIdLong, true);
    }

    private void requireRoleMutation(Long bandIdLong, Long targetUserIdLong, Long roleIdLong, boolean removal) {
        this.requireMembershipManagement(bandIdLong);
        Actor actor = this.getActiveActor();
        RoleEntity role = this.roleRepository.findById(roleIdLong)
                .filter(value -> Objects.equals(value.getBandIdLong(), bandIdLong))
                .orElseThrow(() -> new ResourceNotFoundException("Role not found within the requested band."));
        BandRoleTier roleTier = BandRoleTier.fromRoleName(role.getRoleNameString());

        // Ownership removal requires a separate, explicitly designed transfer operation.
        if (removal && roleTier == BandRoleTier.OWNER) {
            throw new AccessDeniedException("Owner membership cannot be removed directly.");
        }
        if (actor.platformAdminBoolean()) return;

        BandRoleTier actorTier = this.getBandRoleTier(actor.userIdLong(), bandIdLong);
        BandRoleTier targetTier = this.getBandRoleTier(targetUserIdLong, bandIdLong);
        if (Objects.equals(actor.userIdLong(), targetUserIdLong)
                || this.userRepository.isPlatformAdminByUserId(targetUserIdLong)
                || !actorTier.outranks(roleTier)
                || !actorTier.outranks(targetTier)) {
            throw new AccessDeniedException("You do not have permission to modify this membership.");
        }
    }

    private BandRoleTier getBandRoleTier(Long userIdLong, Long bandIdLong) {
        if (this.hasRoleInBand(userIdLong, bandIdLong, OWNER_ROLE)) return BandRoleTier.OWNER;
        if (this.hasRoleInBand(userIdLong, bandIdLong, MANAGER_ROLE)) return BandRoleTier.MANAGER;
        return BandRoleTier.ORDINARY;
    }

    private Actor getActiveActor() {
        Long userIdLong = this.getAuthenticatedUserId();
        JwtAuthenticationToken authentication = (JwtAuthenticationToken) SecurityContextHolder.getContext().getAuthentication();
        UserSecurityState state = this.userRepository.findSecurityStateById(userIdLong)
                .orElseThrow(() -> new AccessDeniedException("Account is unavailable."));
        if (!state.enabled() || state.locked()) {
            throw new AccessDeniedException("Account is inactive or locked.");
        }
        if (JwtTokenVersion.read(authentication.getToken()).orElse(-1L) != state.authVersion()) {
            throw new AuthenticationCredentialsNotFoundException("Session is no longer valid.");
        }
        return new Actor(userIdLong, state.platformAdmin());
    }

    private boolean hasRoleInBand(Long userIdLong, Long bandIdLong, String roleNameString) {
        return this.roleRepository.findByBandIdAndRoleName(bandIdLong, roleNameString)
                .filter(role -> Objects.equals(role.getBandIdLong(), bandIdLong))
                .map(RoleEntity::getRoleIdLong)
                .map(roleIdLong -> this.membershipRepository.existsByUserIdAndBandIdAndRoleId(
                        userIdLong, bandIdLong, roleIdLong))
                .orElse(false);
    }

    private void validateBandId(Long bandIdLong) {
        if (bandIdLong == null || bandIdLong <= 0) {
            throw new IllegalArgumentException("A valid band ID is required.");
        }
    }

    private record Actor(Long userIdLong, boolean platformAdminBoolean) {
    }
}
