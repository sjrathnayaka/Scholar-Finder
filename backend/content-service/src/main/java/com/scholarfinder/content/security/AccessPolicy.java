package com.scholarfinder.content.security;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Coarse, deny-by-default access rules for this service (R2 / ISP-02).
 * Fine-grained ownership checks are done in {@link AuthorizationService}.
 */
@Component
public class AccessPolicy {

    public enum Decision { ALLOW, UNAUTHENTICATED, FORBIDDEN }

    private static final Pattern LIKE = Pattern.compile("^/api/blogs/\\d+/like$");

    public Decision decide(String method, String path, AuthUser user) {
        if ("OPTIONS".equals(method) || path.startsWith("/actuator/health")) {
            return Decision.ALLOW;
        }
        boolean adminArea = path.contains("/admin");
        boolean publicWrite = "POST".equals(method)
                && (path.equals("/api/testimonials") || LIKE.matcher(path).matches());
        boolean read = "GET".equals(method);
        if ((read && !adminArea) || publicWrite) {
            return Decision.ALLOW;
        }
        if (user == null) {
            return Decision.UNAUTHENTICATED;
        }
        return user.isAdmin() ? Decision.ALLOW : Decision.FORBIDDEN;
    }
}
