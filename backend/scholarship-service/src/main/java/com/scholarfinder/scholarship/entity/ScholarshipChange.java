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
 * R5 / ISP-05: history of changes to published scholarships (old and new values of the
 * fields students rely on). Rows are only ever inserted, never updated or deleted.
 */
@Entity
@Table(name = "scholarship_changes", schema = "scholarships")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScholarshipChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "scholarship_id", nullable = false)
    private Long scholarshipId;

    @Column(name = "action", nullable = false, length = 20)
    private String action;

    @Column(name = "changed_by", nullable = false)
    private Long changedBy;

    @Column(name = "changed_by_role", length = 20)
    private String changedByRole;

    @Column(name = "old_values", columnDefinition = "TEXT")
    private String oldValues;

    @Column(name = "new_values", columnDefinition = "TEXT")
    private String newValues;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt;
}
