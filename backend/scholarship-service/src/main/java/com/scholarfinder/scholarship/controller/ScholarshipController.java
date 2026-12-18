package com.scholarfinder.scholarship.controller;

import com.scholarfinder.scholarship.dto.*;
import com.scholarfinder.scholarship.dto.InstitutionApplicationDto;
import com.scholarfinder.scholarship.entity.Scholarship;
import com.scholarfinder.scholarship.service.ApplicationService;
import com.scholarfinder.scholarship.service.ScholarshipService;
import com.scholarfinder.scholarship.support.SafeErrors;
import com.scholarfinder.scholarship.security.AuthorizationService;
import com.scholarfinder.scholarship.security.AuthUser;
import com.scholarfinder.scholarship.service.ScholarshipChangeService;
import com.scholarfinder.scholarship.support.TextSanitizer;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * REST controller for scholarship matching operations.
 */
@RestController
@RequestMapping("/api/scholarships")
@RequiredArgsConstructor
@Slf4j
public class ScholarshipController {

    private final ScholarshipService scholarshipService;
    private final ApplicationService applicationService;
    private final AuthorizationService authorizationService;
    private final ScholarshipChangeService scholarshipChangeService;

    private static final int MAX_PAGE_SIZE = 50;

    // R3 / ISP-03: only these sort orders are accepted; anything else is refused
    private static final Set<String> ALLOWED_SORTS = Set.of("MATCH_DESC", "MATCH_ASC", "DEADLINE_ASC", "DEADLINE_DESC");

    /**
     * Get matched scholarships for a student.
     * 
     * POST /api/scholarships/matches
     * Body: MatchRequest
     */
    @PostMapping("/matches")
    public ResponseEntity<ApiResponse<MatchResponse>> getMatches(@Valid @RequestBody MatchRequest request) {
        // R2: a student can only request their own matches
        authorizationService.requireSelfOrAdmin(request.getStudentUserId());
        // R3: the GET variant below builds this request itself, so the same rules are checked here too
        if (request.getSortBy() != null && !ALLOWED_SORTS.contains(request.getSortBy())) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Unsupported sort order"));
        }
        Integer minMatch = request.getMinimumMatchPercentage();
        if (minMatch != null && (minMatch < 0 || minMatch > 100)) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Minimum match must be between 0 and 100"));
        }
        // R6: cap result size to limit scraping and expensive queries
        if (request.getLimit() == null || request.getLimit() > MAX_PAGE_SIZE || request.getLimit() < 1) {
            request.setLimit(MAX_PAGE_SIZE);
        }
        log.info("Getting scholarship matches for student: {}", request.getStudentUserId());
        
        try {
            MatchResponse matches = scholarshipService.getMatchesForStudent(request);
            return ResponseEntity.ok(ApiResponse.success(matches, "Matches retrieved successfully"));
        } catch (Exception e) {
            log.error("Error getting matches: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Failed to get matches. " + SafeErrors.message(e)));
        }
    }

    /**
     * Get matches for a student by user ID (simplified endpoint).
     * 
     * GET /api/scholarships/matches/{studentUserId}
     */
    @GetMapping("/matches/{studentUserId}")
    public ResponseEntity<ApiResponse<MatchResponse>> getMatchesByUserId(
            @PathVariable Long studentUserId,
            @RequestParam(defaultValue = "0") Integer minMatch,
            @RequestParam(defaultValue = "50") Integer limit,
            @RequestParam(defaultValue = "MATCH_DESC") String sortBy) {
        
        MatchRequest request = MatchRequest.builder()
            .studentUserId(studentUserId)
            .minimumMatchPercentage(minMatch)
            .limit(limit)
            .sortBy(sortBy)
            .build();
        
        return getMatches(request);
    }

    /**
     * Get detailed match result for a specific student-scholarship pair.
     * 
     * GET /api/scholarships/{scholarshipId}/match/{studentUserId}
     */
    @GetMapping("/{scholarshipId}/match/{studentUserId}")
    public ResponseEntity<ApiResponse<MatchResult>> getMatchDetails(
            @PathVariable Long scholarshipId,
            @PathVariable Long studentUserId) {
        
        authorizationService.requireSelfOrAdmin(studentUserId);
        log.info("Getting match details for student {} and scholarship {}", studentUserId, scholarshipId);
        
        try {
            MatchResult result = scholarshipService.getMatchDetails(studentUserId, scholarshipId);
            return ResponseEntity.ok(ApiResponse.success(result, "Match details retrieved"));
        } catch (Exception e) {
            log.error("Error getting match details: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Failed to get match details. " + SafeErrors.message(e)));
        }
    }

    /**
     * Submit a student's application for a scholarship.
     *
     * POST /api/scholarships/{scholarshipId}/apply
     */
    @PostMapping("/{scholarshipId}/apply")
    public ResponseEntity<ApiResponse<ApplicationResponse>> submitApplication(
            @PathVariable Long scholarshipId,
            @Valid @RequestBody ApplicationSubmitRequest request) {

        // R2: only students apply, and always as themselves (the id in the body is ignored)
        AuthUser user = authorizationService.requireAuthenticated();
        if (!user.hasRole("STUDENT")) {
            authorizationService.requireAdmin();
        } else {
            request.setStudentId(user.id());
        }
        // R3: free text that institutions will read is stored without HTML (stored XSS)
        request.setFullName(TextSanitizer.plain(request.getFullName()));
        request.setAchievements(TextSanitizer.plain(request.getAchievements()));
        request.setQualificationSummary(TextSanitizer.plain(request.getQualificationSummary()));
        request.setCoverLetter(TextSanitizer.plain(request.getCoverLetter()));
        log.info("Submitting application for scholarship {}", scholarshipId);

        try {
            ApplicationResponse response = applicationService.submitApplication(scholarshipId, request);
            return ResponseEntity.ok(ApiResponse.success(response, "Application submitted successfully"));
        } catch (Exception e) {
            log.error("Error submitting application: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Failed to submit application. " + SafeErrors.message(e)));
        }
    }

    /**
     * Get all applications submitted by a student.
     *
     * GET /api/scholarships/students/{studentId}/applications
     */
    @GetMapping("/students/{studentId}/applications")
    public ResponseEntity<ApiResponse<List<StudentApplicationDto>>> getStudentApplications(
            @PathVariable Long studentId) {

        authorizationService.requireSelfOrAdmin(studentId);
        log.info("Getting applications for student {}", studentId);

        try {
            List<StudentApplicationDto> applications = applicationService.getApplicationsByStudentId(studentId);
            return ResponseEntity.ok(ApiResponse.success(applications, "Applications retrieved successfully"));
        } catch (Exception e) {
            log.error("Error getting student applications: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Failed to retrieve applications. " + SafeErrors.message(e)));
        }
    }

    /**
     * Get all applications for an institution.
     *
     * GET /api/scholarships/institutions/{institutionId}/applications
     */
    @GetMapping("/institutions/{institutionId}/applications")
    public ResponseEntity<ApiResponse<List<InstitutionApplicationDto>>> getInstitutionApplications(
            @PathVariable Long institutionId) {

        authorizationService.requireAdmin();
        log.info("Getting applications for institution {}", institutionId);

        try {
            List<InstitutionApplicationDto> applications = applicationService.getApplicationsByInstitutionId(institutionId);
            return ResponseEntity.ok(ApiResponse.success(applications, "Applications retrieved successfully"));
        } catch (Exception e) {
            log.error("Error getting applications: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Failed to retrieve applications. " + SafeErrors.message(e)));
        }
    }

    /**
     * Get all applications for an institution by its auth user ID.
     *
     * GET /api/scholarships/institutions/by-user/{userId}/applications
     */
    @GetMapping("/institutions/by-user/{userId}/applications")
    public ResponseEntity<ApiResponse<List<InstitutionApplicationDto>>> getInstitutionApplicationsByUser(
            @PathVariable Long userId) {

        // R2 + R5: only the verified institution itself (or an admin) sees its applicants
        authorizationService.requireVerifiedInstitutionSelfOrAdmin(userId);
        log.info("Getting applications for institution user {}", userId);

        try {
            List<InstitutionApplicationDto> applications =
                applicationService.getApplicationsByInstitutionUserId(userId);
            return ResponseEntity.ok(ApiResponse.success(applications, "Applications retrieved successfully"));
        } catch (Exception e) {
            log.error("Error getting applications by institution user: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Failed to retrieve applications. " + SafeErrors.message(e)));
        }
    }

    /**
     * Get all active scholarships.
     * 
     * GET /api/scholarships
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<Scholarship>>> getActiveScholarships() {
        List<Scholarship> scholarships = scholarshipService.getActiveScholarships();
        return ResponseEntity.ok(ApiResponse.success(scholarships, "Scholarships retrieved"));
    }

    /**
     * Get scholarship by ID.
     * 
     * GET /api/scholarships/{id}
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Scholarship>> getScholarship(@PathVariable Long id) {
        return scholarshipService.getScholarshipById(id)
            .map(s -> ResponseEntity.ok(ApiResponse.success(s, "Scholarship found")))
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Get featured scholarships.
     * 
     * GET /api/scholarships/featured
     */
    @GetMapping("/featured")
    public ResponseEntity<ApiResponse<List<Scholarship>>> getFeaturedScholarships() {
        List<Scholarship> scholarships = scholarshipService.getFeaturedScholarships();
        return ResponseEntity.ok(ApiResponse.success(scholarships, "Featured scholarships retrieved"));
    }

    /**
     * Get all scholarships regardless of status (for admin).
     *
     * GET /api/scholarships/admin/all
     */
    @GetMapping({"/admin/all", "/all"})
    public ResponseEntity<ApiResponse<List<Scholarship>>> getAllScholarships() {
        authorizationService.requireAdmin();
        List<Scholarship> scholarships = scholarshipService.getAllScholarships();
        return ResponseEntity.ok(ApiResponse.success(scholarships, "All scholarships retrieved"));
    }

    /**
     * Update a scholarship (admin).
     *
     * PUT /api/scholarships/admin/{id}
     */
    @PutMapping({"/admin/{id}", "/{id}"})
    public ResponseEntity<ApiResponse<Scholarship>> updateScholarship(
            @PathVariable Long id,
            @Valid @RequestBody ScholarshipUpdateRequest updatedData) {

        AuthUser admin = authorizationService.requireAdmin();
        log.info("Updating scholarship: {}", id);

        try {
            Scholarship before = scholarshipService.getScholarshipById(id).orElse(null);
            String beforeSnapshot = scholarshipChangeService.snapshot(before);
            Scholarship updated = scholarshipService.updateScholarship(id, updatedData);
            // R5: record old and new values of sensitive fields
            scholarshipChangeService.recordUpdate(id, beforeSnapshot, updated, admin);
            return ResponseEntity.ok(ApiResponse.success(updated, "Scholarship updated successfully"));
        } catch (Exception e) {
            log.error("Error updating scholarship: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Failed to update scholarship. " + SafeErrors.message(e)));
        }
    }

    /**
     * Delete a scholarship (admin).
     *
     * DELETE /api/scholarships/admin/{id}
     */
    @DeleteMapping({"/admin/{id}", "/{id}"})
    public ResponseEntity<ApiResponse<Void>> deleteScholarship(@PathVariable Long id) {
        AuthUser admin = authorizationService.requireAdmin();
        log.info("Deleting scholarship: {}", id);

        try {
            String beforeSnapshot = scholarshipChangeService.snapshot(scholarshipService.getScholarshipById(id).orElse(null));
            scholarshipService.deleteScholarship(id);
            scholarshipChangeService.recordDelete(id, beforeSnapshot, admin);
            return ResponseEntity.ok(ApiResponse.success(null, "Scholarship deleted successfully"));
        } catch (Exception e) {
            log.error("Error deleting scholarship: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Failed to delete scholarship. " + SafeErrors.message(e)));
        }
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "service", "scholarship-service"
        ));
    }
}
