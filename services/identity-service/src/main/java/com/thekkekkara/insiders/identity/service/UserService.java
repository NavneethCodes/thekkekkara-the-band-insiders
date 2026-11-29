package com.thekkekkara.insiders.identity.service;

import com.thekkekkara.insiders.identity.domain.User;

public interface UserService {
    User createUser(User user);

    User updateUser(User user);

    User getCurrentUser();

    User updateAccountStatus(Long userIdLong, boolean enabledBoolean, boolean accountLockedBoolean);

    void changeCurrentUserPassword(String currentPasswordString, String newPasswordString);

    void revokeCurrentUserSessions();

    User getUserById(Long userId);

    User getUserByUsername(String usernameString);

    User getUserByEmail(String emailString);

    boolean doesUserExistByUsername(String usernameString);

    boolean doesUserExistByEmail(String emailString);

    void deleteUserById(Long userIdLong);

}
