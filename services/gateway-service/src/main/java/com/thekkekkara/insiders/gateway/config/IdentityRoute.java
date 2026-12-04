package com.thekkekkara.insiders.gateway.config;

import org.springframework.http.HttpMethod;

/** Single source of truth for both forwarding and the gateway security policy. */
enum IdentityRoute {
    LOGIN(HttpMethod.POST, "/api/v1/auth/login", true),
    LOGOUT_ALL(HttpMethod.POST, "/api/v1/auth/logout-all"),
    PROFILE(HttpMethod.GET, "/api/v1/users/me"),
    CREATE_USER(HttpMethod.POST, "/api/v1/users"),
    UPDATE_USER(HttpMethod.PUT, "/api/v1/users/{userId}"),
    UPDATE_USER_STATUS(HttpMethod.PUT, "/api/v1/users/{userId}/status"),
    CHANGE_PASSWORD(HttpMethod.PUT, "/api/v1/users/me/password"),
    GET_USER_BY_ID(HttpMethod.GET, "/api/v1/users/userId"),
    GET_USER_BY_USERNAME(HttpMethod.GET, "/api/v1/users/username"),
    GET_USER_BY_EMAIL(HttpMethod.GET, "/api/v1/users/useremail"),
    DELETE_USER(HttpMethod.DELETE, "/api/v1/users/{userId}"),
    CREATE_BAND(HttpMethod.POST, "/api/v1/bands"),
    GET_BAND_BY_ID(HttpMethod.GET, "/api/v1/bands/bandId"),
    GET_BAND_BY_NAME(HttpMethod.GET, "/api/v1/bands/bandName"),
    UPDATE_BAND(HttpMethod.PUT, "/api/v1/bands/{bandId}"),
    DELETE_BAND(HttpMethod.DELETE, "/api/v1/bands/{bandId}"),
    CREATE_ROLE(HttpMethod.POST, "/api/v1/bands/{bandId}/roles"),
    UPDATE_ROLE(HttpMethod.PUT, "/api/v1/bands/{bandId}/roles/{roleId}"),
    LIST_ROLES(HttpMethod.GET, "/api/v1/bands/{bandId}/roles"),
    GET_ROLE(HttpMethod.GET, "/api/v1/bands/{bandId}/roles/{roleId}"),
    GET_ROLE_BY_NAME(HttpMethod.GET, "/api/v1/bands/{bandId}/roles/name/{roleName}"),
    DELETE_ROLE(HttpMethod.DELETE, "/api/v1/bands/{bandId}/roles/{roleId}"),
    ASSIGN_MEMBERSHIP(HttpMethod.POST, "/api/v1/bands/{bandId}/memberships"),
    LIST_MEMBERS(HttpMethod.GET, "/api/v1/bands/{bandId}/members"),
    LIST_MEMBER_ROLES(HttpMethod.GET, "/api/v1/bands/{bandId}/members/{userId}/roles"),
    REMOVE_MEMBERSHIP(HttpMethod.DELETE, "/api/v1/memberships/{membershipId}"),
    REMOVE_MEMBER(HttpMethod.DELETE, "/api/v1/bands/{bandId}/members/{userId}");

    private final HttpMethod method;
    private final String path;
    private final boolean publicRoute;

    IdentityRoute(HttpMethod method, String path) { this(method, path, false); }

    IdentityRoute(HttpMethod method, String path, boolean publicRoute) {
        this.method = method;
        this.path = path;
        this.publicRoute = publicRoute;
    }

    HttpMethod method() { return method; }
    String path() { return path; }
    boolean publicRoute() { return publicRoute; }
}
