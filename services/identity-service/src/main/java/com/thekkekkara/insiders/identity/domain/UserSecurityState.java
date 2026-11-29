package com.thekkekkara.insiders.identity.domain;

/** Current account security state; never returned by the public user API. */
public record UserSecurityState(Long userId, boolean enabled, boolean locked,
        boolean platformAdmin, long authVersion) {
}
