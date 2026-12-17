package com.scholarfinder.notification.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;

/**
 * Validates the bearer token on every request and applies the coarse access policy
 * (R2 / ISP-02). Client-supplied identity headers such as X-User-Id are replaced with
 * the identity from the validated token so they cannot be spoofed.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String USER_ID_HEADER = "X-User-Id";

    private final JwtVerifier jwtVerifier;
    private final AccessPolicy accessPolicy;
    private final SecurityAuditLogger auditLogger;

    public JwtAuthenticationFilter(JwtVerifier jwtVerifier, AccessPolicy accessPolicy,
                                   SecurityAuditLogger auditLogger) {
        this.jwtVerifier = jwtVerifier;
        this.accessPolicy = accessPolicy;
        this.auditLogger = auditLogger;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        AuthUser user = null;
        String header = request.getHeader("Authorization");
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            user = jwtVerifier.verify(header.substring(7).trim()).orElse(null);
            if (user == null) {
                auditLogger.record("TOKEN_REJECTED", null, request.getMethod(), request.getRequestURI(), "denied");
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired token");
                return;
            }
        }

        AccessPolicy.Decision decision = accessPolicy.decide(
                request.getMethod().toUpperCase(Locale.ROOT), request.getRequestURI(), user);
        if (decision == AccessPolicy.Decision.UNAUTHENTICATED) {
            auditLogger.record("AUTH_REQUIRED", null, request.getMethod(), request.getRequestURI(), "denied");
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication is required");
            return;
        }
        if (decision == AccessPolicy.Decision.FORBIDDEN) {
            auditLogger.record("ACCESS_DENIED", user, request.getMethod(), request.getRequestURI(), "denied");
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "You do not have access to this resource");
            return;
        }

        request.setAttribute(AuthUser.REQUEST_ATTRIBUTE, user);
        filterChain.doFilter(new IdentityHeaderRequest(request, user), response);
    }

    private static void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"success\":false,\"message\":\"" + message + "\"}");
    }

    /** Replaces X-User-Id with the authenticated user's id (or removes it). */
    private static final class IdentityHeaderRequest extends HttpServletRequestWrapper {
        private final String userId;

        IdentityHeaderRequest(HttpServletRequest request, AuthUser user) {
            super(request);
            this.userId = user != null && user.id() != null ? String.valueOf(user.id()) : null;
        }

        @Override
        public String getHeader(String name) {
            if (USER_ID_HEADER.equalsIgnoreCase(name)) {
                return userId;
            }
            return super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            if (USER_ID_HEADER.equalsIgnoreCase(name)) {
                return userId == null ? Collections.emptyEnumeration()
                        : Collections.enumeration(Collections.singletonList(userId));
            }
            return super.getHeaders(name);
        }
    }
}
