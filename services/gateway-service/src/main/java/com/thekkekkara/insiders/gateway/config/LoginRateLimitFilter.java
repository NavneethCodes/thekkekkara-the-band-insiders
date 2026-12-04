package com.thekkekkara.insiders.gateway.config;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

final class LoginRateLimitFilter extends OncePerRequestFilter {
    private final LoginRateLimiter limiter;
    private final PathPatternRequestMatcher login = PathPatternRequestMatcher.withDefaults()
            .matcher(IdentityRoute.LOGIN.method(), IdentityRoute.LOGIN.path());

    LoginRateLimitFilter(LoginRateLimiter limiter) { this.limiter = limiter; }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) { return !login.matches(request); }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean allowed;
        try {
            // Only the direct peer is trusted. Forwarded client identity is a future deployment decision.
            allowed = limiter.allow(request.getRemoteAddr());
        } catch (DataAccessException failure) {
            GatewayErrors.write(response, 503, "Service Unavailable", "Login temporarily unavailable.");
            return;
        }
        if (!allowed) {
            response.setHeader("Retry-After", Long.toString(limiter.windowSeconds()));
            GatewayErrors.write(response, 429, "Too Many Requests", "Please retry later.");
            return;
        }
        chain.doFilter(request, response);
    }
}
