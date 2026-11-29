package com.thekkekkara.insiders.identity.service;

public interface AuthorizationService {
    Long getAuthenticatedUserId();

    void requireActiveUser();

    void requirePlatformAdmin();

    void requireSelfOrPlatformAdmin(Long targetUserIdLong);

    void requireBandMembership(Long bandIdLong);

    void requireBandOwner(Long bandIdLong);

    void requireBandOwnerOrManager(Long bandIdLong);

    void requireMembershipManagement(Long bandIdLong);

    void requireRoleAssignment(Long bandIdLong, Long targetUserIdLong, Long roleIdLong);

    void requireRoleRemoval(Long bandIdLong, Long targetUserIdLong, Long roleIdLong);
}
