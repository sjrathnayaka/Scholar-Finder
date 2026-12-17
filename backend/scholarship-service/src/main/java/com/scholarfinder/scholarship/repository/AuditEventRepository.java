package com.scholarfinder.scholarship.repository;

import com.scholarfinder.scholarship.entity.AuditEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.List;

/** Append-only audit log: no update or delete methods are exposed (R6). */
public interface AuditEventRepository extends Repository<AuditEvent, Long> {

    <S extends AuditEvent> S save(S event);

    List<AuditEvent> findAllByOrderByOccurredAtDesc(Pageable pageable);

    List<AuditEvent> findByEventTypeOrderByOccurredAtDesc(String eventType, Pageable pageable);
}
