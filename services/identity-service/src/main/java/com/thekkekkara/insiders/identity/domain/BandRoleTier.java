package com.thekkekkara.insiders.identity.domain;

import java.util.Locale;
import java.util.Set;

/** Fixed authorization tiers; custom performer roles never grant management powers. */
public enum BandRoleTier {
    ORDINARY(0), MANAGER(1), OWNER(2);

    private static final Set<String> RESERVED_NAMES = Set.of("OWNER", "MANAGER", "MEMBER", "PLATFORM_ADMIN", "ADMIN");
    private final int rank;

    BandRoleTier(int rank) {
        this.rank = rank;
    }

    public boolean outranks(BandRoleTier other) {
        return this.rank > other.rank;
    }

    public static BandRoleTier fromRoleName(String roleName) {
        if ("OWNER".equals(roleName)) return OWNER;
        if ("MANAGER".equals(roleName)) return MANAGER;
        return ORDINARY;
    }

    public static boolean isReservedName(String roleName) {
        return roleName == null || roleName.isBlank()
                || RESERVED_NAMES.contains(roleName.strip().toUpperCase(Locale.ROOT));
    }
}
