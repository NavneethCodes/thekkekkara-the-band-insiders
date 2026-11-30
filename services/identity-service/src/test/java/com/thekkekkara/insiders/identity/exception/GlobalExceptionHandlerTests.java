package com.thekkekkara.insiders.identity.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

class GlobalExceptionHandlerTests {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void internalFailureReturnsGenericErrorWithoutDetails() {
        var result = handler.handleInternalFailure(new IllegalStateException("private test detail"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, result.getStatusCode());
        assertEquals(500, result.getBody().status());
        assertFalse(result.getBody().message().contains("private test detail"));
    }

    @Test
    void providesConsistentHttpStatusCodesAndSafeMessages() {
        assertEquals(HttpStatus.BAD_REQUEST, handler.handleInvalidRequest(new IllegalArgumentException()).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, handler.handleAuthentication(new BadCredentialsException("private test detail")).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, handler.handleAccessDenied(new AccessDeniedException("private test detail")).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, handler.handleResourceNotFoundException(new ResourceNotFoundException("private test detail")).getStatusCode());
        var conflict = handler.handleDataConflict(new DataIntegrityViolationException("private test detail"));
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
        assertEquals(409, conflict.getBody().status());
        assertFalse(conflict.getBody().message().contains("private test detail"));
    }
}
