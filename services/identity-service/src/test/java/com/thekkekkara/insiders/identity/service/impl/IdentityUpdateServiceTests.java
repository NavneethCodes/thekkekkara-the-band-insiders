package com.thekkekkara.insiders.identity.service.impl;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.thekkekkara.insiders.identity.config.PasswordPolicy;
import com.thekkekkara.insiders.identity.domain.Role;
import com.thekkekkara.insiders.identity.domain.User;
import com.thekkekkara.insiders.identity.domain.UserCredentials;
import com.thekkekkara.insiders.identity.domain.AuditAction;
import com.thekkekkara.insiders.identity.entity.BandEntity;
import com.thekkekkara.insiders.identity.entity.RoleEntity;
import com.thekkekkara.insiders.identity.entity.UserEntity;
import com.thekkekkara.insiders.identity.exception.ConflictException;
import com.thekkekkara.insiders.identity.exception.ResourceNotFoundException;
import com.thekkekkara.insiders.identity.repository.BandRepository;
import com.thekkekkara.insiders.identity.repository.RoleRepository;
import com.thekkekkara.insiders.identity.repository.UserRepository;
import com.thekkekkara.insiders.identity.repository.mapper.BandRowMapper;
import com.thekkekkara.insiders.identity.repository.mapper.RoleRowMapper;
import com.thekkekkara.insiders.identity.repository.mapper.UserRowMapper;
import com.thekkekkara.insiders.identity.repository.mapper.BandMembershipMapper;
import com.thekkekkara.insiders.identity.service.AuthorizationService;
import com.thekkekkara.insiders.identity.service.IdentityAuditService;

class IdentityUpdateServiceTests {
    private static final Long BAND_ID = 20L;
    private static final Long ROLE_ID = 30L;
    private static final Long USER_ID = 10L;
    private static final IdentityAuditService NO_OP_AUDIT = (action, target, band, user, role) -> { };

    @Test
    void listingRolesForMissingBandReturnsNotFound() {
        RoleServiceImpl service = new RoleServiceImpl(new RoleStub("VIOLINIST"), new RoleRowMapper(),
                new AuthorizationStub(), new BandStub(), NO_OP_AUDIT);
        assertThrows(ResourceNotFoundException.class, () -> service.getRolesByBandId(999L));
    }

    @Test
    void updatesCustomRoleWithoutChangingBandOrIdentity() {
        RoleStub roles = new RoleStub("VIOLINIST");
        List<AuditAction> events = new ArrayList<>();
        RoleServiceImpl service = new RoleServiceImpl(roles, new RoleRowMapper(), new AuthorizationStub(), new BandStub(),
                (action, target, band, user, role) -> { assertEquals(ROLE_ID, target); assertEquals(BAND_ID, band); events.add(action); });
        Role updated = service.updateRole(BAND_ID, ROLE_ID, " LEAD_VIOLINIST ", "Lead violinist");
        assertEquals(ROLE_ID, updated.getRoleIdLong());
        assertEquals(BAND_ID, updated.getBandIdLong());
        assertEquals("LEAD_VIOLINIST", updated.getRoleNameString());
        assertEquals("Lead violinist", updated.getRoleDescriptionString());
        assertTrue(roles.updated);
        assertEquals(List.of(AuditAction.ROLE_UPDATED), events);
    }

    @Test
    void reservedRoleDefinitionsRemainImmutable() {
        RoleStub roles = new RoleStub("OWNER");
        RoleServiceImpl service = new RoleServiceImpl(roles, new RoleRowMapper(), new AuthorizationStub(), new BandStub(), NO_OP_AUDIT);
        assertThrows(AccessDeniedException.class, () -> service.updateRole(BAND_ID, ROLE_ID, "OWNER", "Changed"));
        assertFalse(roles.updated);
    }

    @Test
    void duplicateCustomRoleNameIsAConflict() {
        RoleStub roles = new RoleStub("VIOLINIST");
        roles.duplicateName = "VOCALIST";
        RoleServiceImpl service = new RoleServiceImpl(roles, new RoleRowMapper(), new AuthorizationStub(), new BandStub(), NO_OP_AUDIT);
        assertThrows(ConflictException.class, () -> service.updateRole(BAND_ID, ROLE_ID, "VOCALIST", null));
        assertFalse(roles.updated);
    }

    @Test
    void userProfileUpdatePreservesAccountStateAndCredentials() {
        UserStub users = new UserStub();
        UserServiceImpl service = new UserServiceImpl(users, new UserRowMapper(), new BCryptPasswordEncoder(), new AuthorizationStub(), NO_OP_AUDIT);
        User updated = service.updateUser(new User(USER_ID, "updated", "updated@example.test", null,
                "Updated", "Name", null, null, null, null));
        assertEquals("updated", updated.getUsernameString());
        assertEquals("updated@example.test", updated.getEmailString());
        assertTrue(updated.getEnabledBoolean());
        assertFalse(updated.getAccountLockedBoolean());
        assertNull(updated.getPasswordHashString());
        assertTrue(users.updated);
    }

    @Test
    void administratorProfileRequiresItsOwner() {
        UserStub users = new UserStub();
        users.platformAdmin = true;
        AuthorizationStub authorization = new AuthorizationStub();
        authorization.actor = 99L;
        UserServiceImpl service = new UserServiceImpl(users, new UserRowMapper(), new BCryptPasswordEncoder(), authorization, NO_OP_AUDIT);
        assertThrows(AccessDeniedException.class, () -> service.updateUser(new User(USER_ID, "updated",
                "updated@example.test", null, "Updated", "Name", null, null, null, null)));
        assertFalse(users.updated);
    }

    @Test
    void userProfileDuplicateEmailIsAConflict() {
        UserStub users = new UserStub();
        users.duplicateEmail = "existing@example.test";
        UserServiceImpl service = new UserServiceImpl(users, new UserRowMapper(), new BCryptPasswordEncoder(), new AuthorizationStub(), NO_OP_AUDIT);
        assertThrows(ConflictException.class, () -> service.updateUser(new User(USER_ID, "updated",
                "existing@example.test", null, "Updated", "Name", null, null, null, null)));
        assertFalse(users.updated);
    }

    @Test
    void emptyBandDeletionRemovesOnlyItsRoleDefinitions() {
        BandStub bands = new BandStub();
        RoleStub roles = new RoleStub("VIOLINIST");
        BandServiceImpl service = new BandServiceImpl(bands, new BandRowMapper(), new AuthorizationStub(), roles, NO_OP_AUDIT);
        service.deleteBandById(BAND_ID);
        assertTrue(roles.deletedForBand);
        assertTrue(bands.deleted);
    }

    @Test
    void nonemptyBandDeletionIsRefused() {
        BandStub bands = new BandStub();
        bands.hasMembers = true;
        RoleStub roles = new RoleStub("VIOLINIST");
        BandServiceImpl service = new BandServiceImpl(bands, new BandRowMapper(), new AuthorizationStub(), roles, NO_OP_AUDIT);
        assertThrows(ConflictException.class, () -> service.deleteBandById(BAND_ID));
        assertFalse(roles.deletedForBand);
        assertFalse(bands.deleted);
    }

    @Test
    void newPasswordPolicyValidatesUtf8Length() {
        assertDoesNotThrow(() -> PasswordPolicy.validateNewPassword("isolated-test-value"));
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validateNewPassword("short"));
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validateNewPassword("é".repeat(37)));
    }

    @Test
    void accountStatusUpdateInvalidatesExistingSessions() {
        UserStub users = new UserStub();
        UserServiceImpl service = new UserServiceImpl(users, new UserRowMapper(), new BCryptPasswordEncoder(), new AuthorizationStub(), NO_OP_AUDIT);
        User result = service.updateAccountStatus(USER_ID, false, true);
        assertFalse(result.getEnabledBoolean());
        assertTrue(result.getAccountLockedBoolean());
        assertEquals(2, users.authVersion);
    }

    @Test
    void platformAdminAccountStatusIsProtected() {
        UserStub users = new UserStub();
        users.platformAdmin = true;
        UserServiceImpl service = new UserServiceImpl(users, new UserRowMapper(), new BCryptPasswordEncoder(), new AuthorizationStub(), NO_OP_AUDIT);
        assertThrows(AccessDeniedException.class, () -> service.updateAccountStatus(USER_ID, false, true));
        assertEquals(1, users.authVersion);
    }

    @Test
    void passwordChangeStoresHashAndInvalidatesSessions() {
        UserStub users = new UserStub();
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
        users.hash = encoder.encode("isolated-test-password");
        UserServiceImpl service = new UserServiceImpl(users, new UserRowMapper(), encoder, new AuthorizationStub(), NO_OP_AUDIT);
        service.changeCurrentUserPassword("isolated-test-password", "updated-test-password");
        assertTrue(encoder.matches("updated-test-password", users.hash));
        assertEquals(2, users.authVersion);
    }

    @Test
    void logoutAllInvalidatesCurrentSessions() {
        UserStub users = new UserStub();
        UserServiceImpl service = new UserServiceImpl(users, new UserRowMapper(), new BCryptPasswordEncoder(), new AuthorizationStub(), NO_OP_AUDIT);
        service.revokeCurrentUserSessions();
        assertEquals(2, users.authVersion);
    }

    @Test
    void rosterResponseContainsOnlyDisplayFields() {
        var response = new BandMembershipMapper().toMemberResponse(new User(USER_ID, "test-member", "private@example.test",
                null, "Test", "Member", true, false, null, null));
        assertEquals(USER_ID, response.userIdLong());
        assertEquals("test-member", response.usernameString());
        assertEquals(4, response.getClass().getRecordComponents().length);
    }

    private static final class RoleStub extends RoleRepository {
        private final RoleEntity role;
        private boolean updated;
        private boolean deletedForBand;
        private String duplicateName;
        RoleStub(String roleName) { super(null); role = new RoleEntity(ROLE_ID, BAND_ID, roleName, null, null, null); }
        @Override public Optional<RoleEntity> findById(Long id) { return ROLE_ID.equals(id) ? Optional.of(role) : Optional.empty(); }
        @Override public boolean existsByBandIdAndRoleName(Long bandId, String name) { return name.equals(duplicateName); }
        @Override public Optional<RoleEntity> update(RoleEntity entity) { updated = true; return Optional.of(entity); }
        @Override public void deleteByBandId(Long bandId) { assertEquals(BAND_ID, bandId); deletedForBand = true; }
    }

    private static final class BandStub extends BandRepository {
        private boolean hasMembers;
        private boolean deleted;
        BandStub() { super(null); }
        @Override public boolean lockById(Long id) { return BAND_ID.equals(id); }
        @Override public Optional<BandEntity> findById(Long id) {
            return BAND_ID.equals(id) ? Optional.of(new BandEntity(BAND_ID, "Test band", null, null, null)) : Optional.empty();
        }
        @Override public boolean hasMemberships(Long id) { return hasMembers; }
        @Override public void deleteById(Long id) { assertEquals(BAND_ID, id); deleted = true; }
    }

    private static final class UserStub extends UserRepository {
        private final UserEntity user = new UserEntity(USER_ID, "original", "original@example.test", null,
                "Original", "Name", true, false, null, null);
        private boolean updated;
        private boolean platformAdmin;
        private String duplicateEmail;
        private String hash;
        private long authVersion = 1;
        UserStub() { super(null); }
        @Override public Optional<UserEntity> lockById(Long id) { return USER_ID.equals(id) ? Optional.of(user) : Optional.empty(); }
        @Override public boolean existsByUsername(String username) { return false; }
        @Override public boolean existsByEmail(String email) { return email.equals(duplicateEmail); }
        @Override public boolean isPlatformAdminByUserId(Long id) { return platformAdmin; }
        @Override public Optional<UserEntity> updateProfile(UserEntity entity) { updated = true; return Optional.of(entity); }
        @Override public Optional<UserEntity> updateAccountStatus(Long id, boolean enabled, boolean locked) {
            user.setEnabledBoolean(enabled); user.setAccountLockedBoolean(locked); authVersion++; return Optional.of(user);
        }
        @Override public Optional<UserCredentials> findCredentialsById(Long id) {
            return Optional.of(new UserCredentials(id, user.getUsernameString(), hash, true, false, platformAdmin, authVersion));
        }
        @Override public boolean updatePassword(Long id, String passwordHash) { hash = passwordHash; authVersion++; return true; }
        @Override public boolean revokeSessions(Long id) { authVersion++; return true; }
    }

    private static final class AuthorizationStub implements AuthorizationService {
        private Long actor = USER_ID;
        @Override public Long getAuthenticatedUserId() { return actor; }
        @Override public void requireActiveUser() { }
        @Override public void requirePlatformAdmin() { }
        @Override public void requireSelfOrPlatformAdmin(Long id) { }
        @Override public void requireBandMembership(Long id) { }
        @Override public void requireBandOwner(Long id) { }
        @Override public void requireBandOwnerOrManager(Long id) { }
        @Override public void requireMembershipManagement(Long id) { }
        @Override public void requireRoleAssignment(Long bandId, Long target, Long roleId) { throw new UnsupportedOperationException(); }
        @Override public void requireRoleRemoval(Long bandId, Long target, Long roleId) { throw new UnsupportedOperationException(); }
    }
}
