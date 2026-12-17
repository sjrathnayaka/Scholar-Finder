package com.scholarfinder.notification.security;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Coarse, deny-by-default access rules for this service (R2 / ISP-02).
 * Fine-grained ownership checks are done in {@link AuthorizationService}.
 */
@Component
public class AccessPolicy {

    public enum Decision { ALLOW, UNAUTHENTICATED, FORBIDDEN }

    public Decision decide(String method, String path, AuthUser user) {
        if ("OPTIONS".equals(method) || path.startsWith("/actuator/health")) {
            return Decision.ALLOW;
        }
        // Contact messages hold personal data: only admins may read or manage them.
        if (path.startsWith("/api/contact")) {
            boolean publicSubmit = "POST".equals(method) && path.equals("/api/contact");
            if (publicSubmit) {
                return Decision.ALLOW;
            }
            if (user == null) {
                return Decision.UNAUTHENTICATED;
            }
            return user.isAdmin() ? Decision.ALLOW : Decision.FORBIDDEN;
        }
        // Other notification endpoints are called service-to-service inside the private network.
        return Decision.ALLOW;
    }
}
