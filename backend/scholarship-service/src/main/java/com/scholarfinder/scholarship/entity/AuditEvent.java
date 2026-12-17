package com.scholarfinder.scholarship.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * R6 / ISP-06: security audit event. The application only inserts and reads these rows.
 */
@Entity
@Table(name = "audit_events", schema = "scholarships")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_type", nullable = false, length = 40)
    private String eventType;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "user_role", length = 20)
    private String userRole;

    @Column(name = "http_method", length = 10)
    private String httpMethod;

    @Column(name = "path", length = 255)
    private String path;

    @Column(name = "outcome", length = 20)
    private String outcome;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;
}
