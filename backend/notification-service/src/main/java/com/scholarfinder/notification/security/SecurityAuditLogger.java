package com.scholarfinder.notification.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Writes structured security events (R6 / ISP-06). Values are sanitised so that
 * log injection is not possible and no secrets are written.
 */
@Component
public class SecurityAuditLogger {

    private static final Logger AUDIT = LoggerFactory.getLogger("SECURITY_AUDIT");

    public void record(String event, AuthUser user, String method, String path, String outcome) {
        if (AUDIT.isInfoEnabled()) {
            AUDIT.info("event={} userId={} role={} method={} path={} outcome={}",
                    clean(event),
                    user != null ? user.id() : "anonymous",
                    user != null ? clean(user.role()) : "-",
                    clean(method),
                    clean(path),
                    clean(outcome));
        }
    }

    private static String clean(String value) {
        if (value == null) {
            return "-";
        }
        String trimmed = value.length() > 200 ? value.substring(0, 200) : value;
        return trimmed.replaceAll("[\\r\\n\\t]", "_");
    }
}
