package com.scholarfinder.scholarship.security;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Coarse, deny-by-default access rules for this service (R2 / ISP-02).
 * Fine-grained ownership checks are done in {@link AuthorizationService}.
 */
@Component
public class AccessPolicy {

    public enum Decision { ALLOW, UNAUTHENTICATED, FORBIDDEN }

    private static final Pattern NUMERIC_ID = Pattern.compile("^/api/scholarships/\\d+$");

    public Decision decide(String method, String path, AuthUser user) {
        if ("OPTIONS".equals(method) || path.startsWith("/actuator/health")) {
            return Decision.ALLOW;
        }
        if ("GET".equals(method) && (path.equals("/api/scholarships")
                || path.equals("/api/scholarships/featured")
                || path.equals("/api/scholarships/health")
                || NUMERIC_ID.matcher(path).matches())) {
            return Decision.ALLOW;
        }
        if (user == null) {
            return Decision.UNAUTHENTICATED;
        }
        boolean adminArea = path.contains("/admin") || path.equals("/api/scholarships/all")
                || (path.startsWith("/api/scholarships/institutions/") && !path.contains("/by-user/"));
        boolean scholarshipWrite = ("PUT".equals(method) || "DELETE".equals(method))
                && NUMERIC_ID.matcher(path).matches();
        if ((adminArea || scholarshipWrite) && !user.isAdmin()) {
            return Decision.FORBIDDEN;
        }
        return Decision.ALLOW;
    }
}
