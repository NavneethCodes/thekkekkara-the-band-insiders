
package com.thekkekkara.insiders.identity.service.impl;

import java.util.Objects;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.thekkekkara.insiders.identity.domain.User;
import com.thekkekkara.insiders.identity.domain.UserCredentials;
import com.thekkekkara.insiders.identity.domain.AuditAction;
import com.thekkekkara.insiders.identity.config.PasswordPolicy;
import com.thekkekkara.insiders.identity.entity.UserEntity;
import com.thekkekkara.insiders.identity.exception.ResourceNotFoundException;
import com.thekkekkara.insiders.identity.exception.ConflictException;
import com.thekkekkara.insiders.identity.repository.UserRepository;
import com.thekkekkara.insiders.identity.repository.mapper.UserRowMapper;
import com.thekkekkara.insiders.identity.service.UserService;
import com.thekkekkara.insiders.identity.service.AuthorizationService;
import com.thekkekkara.insiders.identity.service.IdentityAuditService;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository repository;
    private final UserRowMapper mapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthorizationService authorizationService;
    private final IdentityAuditService auditService;

    public UserServiceImpl(
            UserRepository repository,
            UserRowMapper mapper,
            PasswordEncoder passwordEncoder,
            AuthorizationService authorizationService,
            IdentityAuditService auditService) {
        this.repository = repository;
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public User createUser(User user) {
        this.authorizationService.requirePlatformAdmin();
        PasswordPolicy.validateNewPassword(user.getPasswordHashString());
        if (doesUserExistByUsername(user.getUsernameString())) {
            throw new ConflictException("Username already taken.");
        }

        if (doesUserExistByEmail(user.getEmailString())) {
            throw new ConflictException("Email already taken.");
        }

        String encodedPassword = this.passwordEncoder.encode(
                user.getPasswordHashString());

        User userWithEncodedPassword = new User(
                null,
                user.getUsernameString(),
                user.getEmailString(),
                encodedPassword,
                user.getFirstNameString(),
                user.getLastNameString(),
                true,
                false,
                null,
                null);

        UserEntity entity = this.mapper.toEntity(userWithEncodedPassword);
        UserEntity savedEntity = this.repository.save(entity);
        this.auditService.record(AuditAction.USER_CREATED, savedEntity.getUserIdLong(), null, null, null);

        return this.mapper.toDomain(savedEntity);
    }

    @Override
    @Transactional
    public User updateUser(User user) {
        Long userIdLong = user.getUserIdLong();
        this.authorizationService.requireSelfOrPlatformAdmin(userIdLong);

        UserEntity existing = this.repository.lockById(userIdLong)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        this.authorizationService.requireSelfOrPlatformAdmin(userIdLong);
        if (!Objects.equals(this.authorizationService.getAuthenticatedUserId(), userIdLong)
                && this.repository.isPlatformAdminByUserId(userIdLong)) {
            throw new AccessDeniedException("Platform administrator profiles can only be edited by their owner.");
        }

        String username = this.validateProfileField(user.getUsernameString(), 100);
        String email = this.validateProfileField(user.getEmailString(), 255);
        String firstName = this.validateProfileField(user.getFirstNameString(), 100);
        String lastName = this.validateProfileField(user.getLastNameString(), 100);

        if (!Objects.equals(existing.getUsernameString(), username)
                && this.repository.existsByUsername(username)) {
            throw new ConflictException("Username already taken.");
        }
        if (!Objects.equals(existing.getEmailString(), email)
                && this.repository.existsByEmail(email)) {
            throw new ConflictException("Email already taken.");
        }

        existing.setUsernameString(username);
        existing.setEmailString(email);
        existing.setFirstNameString(firstName);
        existing.setLastNameString(lastName);
        User updated = this.repository.updateProfile(existing).map(this.mapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        this.auditService.record(AuditAction.USER_PROFILE_UPDATED, userIdLong, null, null, null);
        return updated;
    }

    @Override
    public User getCurrentUser() {
        return this.getUserById(this.authorizationService.getAuthenticatedUserId());
    }

    @Override
    @Transactional
    public User updateAccountStatus(Long userIdLong, boolean enabledBoolean, boolean accountLockedBoolean) {
        this.authorizationService.requirePlatformAdmin();
        this.repository.lockById(userIdLong).orElseThrow(() -> new ResourceNotFoundException("User not found."));
        this.authorizationService.requirePlatformAdmin();
        if (this.repository.isPlatformAdminByUserId(userIdLong)) {
            throw new AccessDeniedException("Platform administrator accounts cannot be disabled or locked here.");
        }
        User updated = this.repository.updateAccountStatus(userIdLong, enabledBoolean, accountLockedBoolean)
                .map(this.mapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        this.auditService.record(AuditAction.USER_STATUS_UPDATED, userIdLong, null, null, null);
        return updated;
    }

    @Override
    @Transactional
    public void changeCurrentUserPassword(String currentPasswordString, String newPasswordString) {
        Long userIdLong = this.lockCurrentUser();
        PasswordPolicy.validateNewPassword(newPasswordString);
        if (!PasswordPolicy.isValidLoginPassword(currentPasswordString)) {
            throw new BadCredentialsException("Invalid current password.");
        }
        UserCredentials credentials = this.repository.findCredentialsById(userIdLong)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (!this.passwordEncoder.matches(currentPasswordString, credentials.passwordHash())) {
            throw new BadCredentialsException("Invalid current password.");
        }
        if (Objects.equals(currentPasswordString, newPasswordString)) {
            throw new IllegalArgumentException("New password must differ from the current password.");
        }
        if (!this.repository.updatePassword(userIdLong, this.passwordEncoder.encode(newPasswordString))) {
            throw new ResourceNotFoundException("User not found.");
        }
        this.auditService.record(AuditAction.USER_PASSWORD_CHANGED, userIdLong, null, null, null);
    }

    @Override
    @Transactional
    public void revokeCurrentUserSessions() {
        Long userIdLong = this.lockCurrentUser();
        if (!this.repository.revokeSessions(userIdLong)) throw new ResourceNotFoundException("User not found.");
        this.auditService.record(AuditAction.USER_SESSIONS_REVOKED, userIdLong, null, null, null);
    }

    private Long lockCurrentUser() {
        this.authorizationService.requireActiveUser();
        Long userIdLong = this.authorizationService.getAuthenticatedUserId();
        this.repository.lockById(userIdLong).orElseThrow(() -> new ResourceNotFoundException("User not found."));
        this.authorizationService.requireActiveUser();
        return userIdLong;
    }

    private String validateProfileField(String value, int maxLength) {
        if (value == null || value.isBlank() || value.strip().length() > maxLength
                || value.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Invalid profile field.");
        }
        return value.strip();
    }

    @Override
    public User getUserById(Long userIdLong) {
        this.authorizationService.requireSelfOrPlatformAdmin(userIdLong);
        return this.repository.findById(userIdLong)
                .map(this.mapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found with ID: " + userIdLong));
    }

    @Override
    public User getUserByUsername(String usernameString) {
        this.authorizationService.requirePlatformAdmin();
        return this.repository.findByUsername(usernameString)
                .map(this.mapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found with username: " + usernameString));
    }

    @Override
    public User getUserByEmail(String emailString) {
        this.authorizationService.requirePlatformAdmin();
        return this.repository.findByEmail(emailString)
                .map(this.mapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found with email: " + emailString));
    }

    @Override
    public boolean doesUserExistByUsername(String usernameString) {
        return this.repository.existsByUsername(usernameString);
    }

    @Override
    public boolean doesUserExistByEmail(String emailString) {
        return this.repository.existsByEmail(emailString);
    }

    @Override
    @Transactional
    public void deleteUserById(Long userIdLong) {
        this.authorizationService.requirePlatformAdmin();
        this.repository.lockById(userIdLong).orElseThrow(() -> new ResourceNotFoundException("User not found."));
        this.authorizationService.requirePlatformAdmin();

        if (this.repository.isPlatformAdminByUserId(userIdLong)) {
            throw new AccessDeniedException("Platform administrator accounts cannot be deleted directly.");
        }

        this.repository.deleteById(userIdLong);
        this.auditService.record(AuditAction.USER_DELETED, userIdLong, null, null, null);
    }

}
