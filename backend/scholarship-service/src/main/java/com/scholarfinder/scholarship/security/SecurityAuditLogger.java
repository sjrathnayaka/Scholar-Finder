package com.scholarfinder.scholarship.security;

import com.scholarfinder.scholarship.entity.AuditEvent;
import com.scholarfinder.scholarship.repository.AuditEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Writes structured security events (R6 / ISP-06) to the log and to the append-only
 * audit_events table. Values are sanitised and no secrets are recorded.
 */
@Component
public class SecurityAuditLogger {

    private static final Logger AUDIT = LoggerFactory.getLogger("SECURITY_AUDIT");

    private final AuditEventRepository repository;

    public SecurityAuditLogger(AuditEventRepository repository) {
        this.repository = repository;
    }

    public void record(String event, AuthUser user, String method, String path, String outcome) {
        String cleanEvent = clean(event, 40);
        String cleanPath = clean(path, 255);
        if (AUDIT.isInfoEnabled()) {
            AUDIT.info("event={} userId={} role={} method={} path={} outcome={}",
                    cleanEvent,
                    user != null ? user.id() : "anonymous",
                    user != null ? clean(user.role(), 20) : "-",
                    clean(method, 10),
                    cleanPath,
                    clean(outcome, 20));
        }
        try {
            repository.save(AuditEvent.builder()
                    .eventType(cleanEvent)
                    .userId(user != null ? user.id() : null)
                    .userRole(user != null ? clean(user.role(), 20) : null)
                    .httpMethod(clean(method, 10))
                    .path(cleanPath)
                    .outcome(clean(outcome, 20))
                    .occurredAt(LocalDateTime.now())
                    .build());
        } catch (RuntimeException e) {
            AUDIT.warn("event=AUDIT_WRITE_FAILED reason={}", e.getClass().getSimpleName());
        }
    }

    private static String clean(String value, int max) {
        if (value == null) {
            return "-";
        }
        String trimmed = value.length() > max ? value.substring(0, max) : value;
        return trimmed.replaceAll("[\\r\\n\\t]", "_");
    }
}
