package com.scholarfinder.scholarship.controller;

import com.scholarfinder.scholarship.dto.ApiResponse;
import com.scholarfinder.scholarship.entity.ScholarshipChange;
import com.scholarfinder.scholarship.security.AuthorizationService;
import com.scholarfinder.scholarship.service.ScholarshipChangeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Admin-only view of scholarship change history (R5).
 */
@RestController
@RequestMapping("/api/scholarships/admin")
@RequiredArgsConstructor
public class AuditController {

    private final ScholarshipChangeService scholarshipChangeService;
    private final AuthorizationService authorizationService;

    @GetMapping("/{scholarshipId}/history")
    public ResponseEntity<ApiResponse<List<ScholarshipChange>>> history(@PathVariable Long scholarshipId) {
        authorizationService.requireAdmin();
        return ResponseEntity.ok(ApiResponse.success(scholarshipChangeService.history(scholarshipId),
                "Scholarship history retrieved"));
    }
}
