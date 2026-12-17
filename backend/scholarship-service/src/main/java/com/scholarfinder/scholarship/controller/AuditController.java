package com.scholarfinder.scholarship.controller;

import com.scholarfinder.scholarship.dto.ApiResponse;
import com.scholarfinder.scholarship.entity.AuditEvent;
import com.scholarfinder.scholarship.entity.ScholarshipChange;
import com.scholarfinder.scholarship.repository.AuditEventRepository;
import com.scholarfinder.scholarship.security.AuthorizationService;
import com.scholarfinder.scholarship.service.ScholarshipChangeService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Admin-only views of security events (R6) and scholarship change history (R5).
 */
@RestController
@RequestMapping("/api/scholarships/admin")
@RequiredArgsConstructor
public class AuditController {

    private static final int MAX_PAGE_SIZE = 50;

    private final AuditEventRepository auditEventRepository;
    private final ScholarshipChangeService scholarshipChangeService;
    private final AuthorizationService authorizationService;

    @GetMapping("/security-events")
    public ResponseEntity<ApiResponse<List<AuditEvent>>> securityEvents(
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "50") int size) {
        authorizationService.requireAdmin();
        PageRequest page = PageRequest.of(0, Math.max(1, Math.min(size, MAX_PAGE_SIZE)));
        List<AuditEvent> events = (type == null || type.isBlank())
                ? auditEventRepository.findAllByOrderByOccurredAtDesc(page)
                : auditEventRepository.findByEventTypeOrderByOccurredAtDesc(type.trim(), page);
        return ResponseEntity.ok(ApiResponse.success(events, "Security events retrieved"));
    }

    @GetMapping("/{scholarshipId}/history")
    public ResponseEntity<ApiResponse<List<ScholarshipChange>>> history(@PathVariable Long scholarshipId) {
        authorizationService.requireAdmin();
        return ResponseEntity.ok(ApiResponse.success(scholarshipChangeService.history(scholarshipId),
                "Scholarship history retrieved"));
    }
}
