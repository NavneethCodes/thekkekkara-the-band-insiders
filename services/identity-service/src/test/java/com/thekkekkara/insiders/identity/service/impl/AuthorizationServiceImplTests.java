package com.thekkekkara.insiders.identity.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import com.thekkekkara.insiders.identity.entity.RoleEntity;
import com.thekkekkara.insiders.identity.entity.UserEntity;
import com.thekkekkara.insiders.identity.domain.BandRoleTier;
import com.thekkekkara.insiders.identity.domain.UserSecurityState;
import com.thekkekkara.insiders.identity.config.JwtTokenVersion;
import com.thekkekkara.insiders.identity.repository.BandMembershipRepository;
import com.thekkekkara.insiders.identity.repository.RoleRepository;
import com.thekkekkara.insiders.identity.repository.UserRepository;

class AuthorizationServiceImplTests {
    private static final Long USER_ID = 10L;
    private static final Long BAND_ID = 20L;
    private static final Long ROLE_ID = 30L;
    private static final Long TARGET_ID = 11L;
    private static final Long MANAGER_ID = 31L;
    private static final Long MEMBER_ID = 32L;
    private static final Long CUSTOM_ID = 33L;

    private UserStub users;
    private RoleStub roles;
    private MembershipStub memberships;
    private AuthorizationServiceImpl authorization;

    @BeforeEach
    void setUp() {
        users = new UserStub();
        roles = new RoleStub();
        memberships = new MembershipStub();
        authorization = new AuthorizationServiceImpl(users, roles, memberships);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void readsAuthenticatedSubject() {
        authenticate();
        assertEquals(USER_ID, authorization.getAuthenticatedUserId());
    }

    @Test
    void requiresAuthentication() {
        assertThrows(AuthenticationCredentialsNotFoundException.class, authorization::requireActiveUser);
    }

    @Test
    void activePlatformAdministratorMayManageBand() {
        activeUser(true);
        assertDoesNotThrow(authorization::requirePlatformAdmin);
        assertDoesNotThrow(() -> authorization.requireMembershipManagement(BAND_ID));
    }

    @Test
    void lockedAccountIsDenied() {
        authenticate();
        UserEntity user = new UserEntity();
        user.setEnabledBoolean(true);
        user.setAccountLockedBoolean(true);
        users.user = user;
        assertThrows(AccessDeniedException.class, authorization::requireActiveUser);
    }

    @Test
    void missingAccountIsDenied() {
        authenticate();
        assertThrows(AccessDeniedException.class, authorization::requireActiveUser);
    }

    @Test
    void activeMemberMayReadOwnBand() {
        activeUser(false);
        memberships.member = true;
        assertDoesNotThrow(() -> authorization.requireBandMembership(BAND_ID));
        assertDoesNotThrow(() -> authorization.requireSelfOrPlatformAdmin(USER_ID));
        assertThrows(AccessDeniedException.class, () -> authorization.requireMembershipManagement(BAND_ID));
    }

    @Test
    void platformAdminPermissionRequiresDatabaseFlag() {
        activeUser(false);
        assertThrows(AccessDeniedException.class, authorization::requirePlatformAdmin);
    }

    @Test
    void changedAuthenticationVersionInvalidatesPreviousSession() {
        activeUser(false);
        users.authVersion = 2;
        assertThrows(AuthenticationCredentialsNotFoundException.class, authorization::requireActiveUser);
    }

    @Test
    void bandOwnerMayManageMemberships() {
        activeUser(false);
        grantRole("OWNER");
        assertDoesNotThrow(() -> authorization.requireMembershipManagement(BAND_ID));
    }

    @Test
    void bandManagerMayUpdateBandAndManageOrdinaryMemberships() {
        activeUser(false);
        grantRole("MANAGER");
        assertDoesNotThrow(() -> authorization.requireBandOwnerOrManager(BAND_ID));
        assertDoesNotThrow(() -> authorization.requireMembershipManagement(BAND_ID));
        addRole(MEMBER_ID, "MEMBER");
        addRole(CUSTOM_ID, "VIOLINIST");
        assertDoesNotThrow(() -> authorization.requireRoleAssignment(BAND_ID, TARGET_ID, MEMBER_ID));
        assertDoesNotThrow(() -> authorization.requireRoleRemoval(BAND_ID, TARGET_ID, CUSTOM_ID));
    }

    @Test
    void ownerMayManageManagerRole() {
        activeUser(false);
        grantRole("OWNER");
        addRole(MANAGER_ID, "MANAGER");
        assertDoesNotThrow(() -> authorization.requireRoleAssignment(BAND_ID, TARGET_ID, MANAGER_ID));
        assertDoesNotThrow(() -> authorization.requireRoleRemoval(BAND_ID, TARGET_ID, MANAGER_ID));
    }

    @Test
    void managerRoleIsRestrictedToOrdinaryAssignments() {
        activeUser(false);
        grantRole("MANAGER");
        addRole(MEMBER_ID, "MEMBER");
        assertThrows(AccessDeniedException.class, () -> authorization.requireRoleAssignment(BAND_ID, TARGET_ID, ROLE_ID));
        memberships.assign(TARGET_ID, ROLE_ID);
        assertThrows(AccessDeniedException.class, () -> authorization.requireRoleRemoval(BAND_ID, TARGET_ID, MEMBER_ID));
    }

    @Test
    void ownerCannotModifyOwnMemberships() {
        activeUser(false);
        grantRole("OWNER");
        addRole(MEMBER_ID, "MEMBER");
        assertThrows(AccessDeniedException.class, () -> authorization.requireRoleAssignment(BAND_ID, USER_ID, MEMBER_ID));
    }

    @Test
    void targetPlatformAdministratorIsProtectedFromBandLevelChanges() {
        activeUser(false);
        grantRole("OWNER");
        addRole(MEMBER_ID, "MEMBER");
        users.targetPlatformAdmin = true;
        assertThrows(AccessDeniedException.class, () -> authorization.requireRoleAssignment(BAND_ID, TARGET_ID, MEMBER_ID));
    }

    @Test
    void platformAdminMayAssignButNotDirectlyRemoveOwnership() {
        activeUser(true);
        addRole(ROLE_ID, "OWNER");
        assertDoesNotThrow(() -> authorization.requireRoleAssignment(BAND_ID, TARGET_ID, ROLE_ID));
        assertThrows(AccessDeniedException.class, () -> authorization.requireRoleRemoval(BAND_ID, TARGET_ID, ROLE_ID));
    }

    @Test
    void customRolesAndReservedNamesHaveFixedClassification() {
        assertEquals(BandRoleTier.ORDINARY, BandRoleTier.fromRoleName("VIOLINIST"));
        assertEquals(BandRoleTier.MANAGER, BandRoleTier.fromRoleName("MANAGER"));
        assertEquals(BandRoleTier.OWNER, BandRoleTier.fromRoleName("OWNER"));
        assertEquals(true, BandRoleTier.isReservedName(" owner "));
        assertEquals(true, BandRoleTier.isReservedName("PLATFORM_ADMIN"));
    }

    private void addRole(Long roleId, String roleName) {
        roles.roleById.put(roleId, new RoleEntity(roleId, BAND_ID, roleName, null, null, null));
    }

    private void authenticate() {
        Jwt jwt = Jwt.withTokenValue("unit-test-token")
                .header("alg", "RS256")
                .subject(USER_ID.toString())
                .claim(JwtTokenVersion.CLAIM, 1L)
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    }

    private void activeUser(boolean platformAdmin) {
        authenticate();
        UserEntity user = new UserEntity();
        user.setEnabledBoolean(true);
        user.setAccountLockedBoolean(false);
        users.user = user;
        users.platformAdmin = platformAdmin;
    }

    private void grantRole(String roleName) {
        addRole(ROLE_ID, roleName);
        memberships.assign(USER_ID, ROLE_ID);
    }

    private static class UserStub extends UserRepository {
        private UserEntity user;
        private boolean platformAdmin;
        private boolean targetPlatformAdmin;
        private long authVersion = 1;

        UserStub() { super(null); }

        @Override
        public Optional<UserEntity> findById(Long id) {
            return USER_ID.equals(id) ? Optional.ofNullable(user) : Optional.empty();
        }

        @Override
        public Optional<UserSecurityState> findSecurityStateById(Long id) {
            return findById(id).map(value -> new UserSecurityState(id, value.getEnabledBoolean(),
                    value.getAccountLockedBoolean(), platformAdmin, authVersion));
        }

        @Override
        public boolean isPlatformAdminByUserId(Long id) {
            return (USER_ID.equals(id) && platformAdmin) || (TARGET_ID.equals(id) && targetPlatformAdmin);
        }
    }

    private static class RoleStub extends RoleRepository {
        private final Map<Long, RoleEntity> roleById = new HashMap<>();

        RoleStub() { super(null); }

        @Override
        public Optional<RoleEntity> findByBandIdAndRoleName(Long bandId, String roleName) {
            return roleById.values().stream().filter(value -> bandId.equals(value.getBandIdLong())
                    && roleName.equals(value.getRoleNameString())).findFirst();
        }

        @Override
        public Optional<RoleEntity> findById(Long roleId) {
            return Optional.ofNullable(roleById.get(roleId));
        }
    }

    private static class MembershipStub extends BandMembershipRepository {
        private boolean member;
        private final Map<Long, Set<Long>> assignedRoles = new HashMap<>();

        MembershipStub() { super(null); }

        @Override
        public boolean existsByUserIdAndBandId(Long userId, Long bandId) {
            return BAND_ID.equals(bandId) && ((member && USER_ID.equals(userId)) || assignedRoles.containsKey(userId));
        }

        @Override
        public boolean existsByUserIdAndBandIdAndRoleId(Long userId, Long bandId, Long roleId) {
            return BAND_ID.equals(bandId) && assignedRoles.getOrDefault(userId, Set.of()).contains(roleId);
        }

        private void assign(Long userId, Long roleId) {
            assignedRoles.computeIfAbsent(userId, ignored -> new HashSet<>()).add(roleId);
        }
    }
}
