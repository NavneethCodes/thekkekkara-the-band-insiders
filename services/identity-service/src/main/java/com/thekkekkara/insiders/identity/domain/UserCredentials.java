package com.thekkekkara.insiders.identity.domain;

/** Internal authentication snapshot: credential and session version come from the same row. */
public record UserCredentials(Long userId, String username, String passwordHash, boolean enabled,
        boolean locked, boolean platformAdmin, long authVersion) {

    @Override
    public String toString() {
        return "UserCredentials[redacted]";
    }
}
