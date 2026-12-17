package com.scholarfinder.notification.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

/**
 * Central authorisation service (R2 / ISP-02). Every protected controller calls this
 * service instead of writing its own checks. Deny by default.
 */
@Service
public class AuthorizationService {

    private final SecurityAuditLogger auditLogger;

    public AuthorizationService(SecurityAuditLogger auditLogger) {
        this.auditLogger = auditLogger;
    }

    public Optional<AuthUser> currentUser() {
        HttpServletRequest request = currentRequest();
        if (request == null) {
            return Optional.empty();
        }
        Object value = request.getAttribute(AuthUser.REQUEST_ATTRIBUTE);
        return value instanceof AuthUser user ? Optional.of(user) : Optional.empty();
    }

    public AuthUser requireAuthenticated() {
        return currentUser().orElseThrow(() -> {
            audit("AUTH_REQUIRED", null, "denied");
            return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        });
    }

    public AuthUser requireAdmin() {
        AuthUser user = requireAuthenticated();
        if (!user.isAdmin()) {
            throw forbidden(user);
        }
        return user;
    }

    /** The caller must own the record (same user id) or be an admin. */
    public AuthUser requireSelfOrAdmin(Long ownerUserId) {
        AuthUser user = requireAuthenticated();
        if (user.isAdmin()) {
            return user;
        }
        if (ownerUserId == null || !ownerUserId.equals(user.id())) {
            throw forbidden(user);
        }
        return user;
    }

    /** The caller must be a verified institution acting on its own data, or an admin. */
    public AuthUser requireVerifiedInstitutionSelfOrAdmin(Long institutionUserId) {
        AuthUser user = requireAuthenticated();
        if (user.isAdmin()) {
            return user;
        }
        if (!user.isVerifiedInstitution() || institutionUserId == null
                || !institutionUserId.equals(user.id())) {
            throw forbidden(user);
        }
        return user;
    }

    private ResponseStatusException forbidden(AuthUser user) {
        audit("ACCESS_DENIED", user, "denied");
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this resource");
    }

    private void audit(String event, AuthUser user, String outcome) {
        HttpServletRequest request = currentRequest();
        auditLogger.record(event, user,
                request != null ? request.getMethod() : "-",
                request != null ? request.getRequestURI() : "-",
                outcome);
    }

    private static HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }
}
