package com.thekkekkara.insiders.gateway.config;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IdentityRouteTests {

    @Test
    void routeCatalogHasUniqueMethodAndPathPairs() {
        var routes = IdentityRoute.values();
        Set<String> contracts = Arrays.stream(routes)
                .map(route -> route.method() + " " + route.path()).collect(Collectors.toSet());
        assertEquals(27, routes.length);
        assertEquals(routes.length, contracts.size());
        assertTrue(Arrays.stream(routes).allMatch(route -> route.path().startsWith("/api/v1/")));
    }

    @Test
    void loginIsTheOnlyPublicIdentityRoute() {
        assertEquals(Set.of(IdentityRoute.LOGIN), Arrays.stream(IdentityRoute.values())
                .filter(IdentityRoute::publicRoute).collect(Collectors.toSet()));
    }

    @Test
    void realDataTargetIsNotEnabledForReview() {
        assertThrows(IllegalArgumentException.class, () -> new GatewayRoutes().identityRoutes("http://127.0.0.1:18084"));
    }
}
