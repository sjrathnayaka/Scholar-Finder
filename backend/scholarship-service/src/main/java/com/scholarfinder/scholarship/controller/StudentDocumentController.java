package com.scholarfinder.scholarship.controller;

import com.scholarfinder.scholarship.dto.ApiResponse;
import com.scholarfinder.scholarship.dto.StudentDocumentDto;
import com.scholarfinder.scholarship.service.StudentDocumentService;
import com.scholarfinder.scholarship.support.SafeErrors;
import com.scholarfinder.scholarship.security.AuthorizationService;
import com.scholarfinder.scholarship.security.SecurityAuditLogger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/scholarships/students/{studentId}/documents")
@RequiredArgsConstructor
@Slf4j
public class StudentDocumentController {

    private final StudentDocumentService studentDocumentService;
    private final AuthorizationService authorizationService;
    private final SecurityAuditLogger auditLogger;

    @GetMapping
    public ResponseEntity<ApiResponse<List<StudentDocumentDto>>> getDocuments(
            @PathVariable Long studentId) {
        // R2 + R4: documents are released only to their owner (or an admin)
        var user = authorizationService.requireSelfOrAdmin(studentId);
        auditLogger.record("DOCUMENT_LIST", user, "GET", "/api/scholarships/students/" + studentId + "/documents", "allowed");
        try {
            List<StudentDocumentDto> documents = studentDocumentService.getDocuments(studentId);
            return ResponseEntity.ok(ApiResponse.success(documents, "Student documents retrieved"));
        } catch (Exception e) {
            log.error("Error retrieving student documents: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Failed to retrieve student documents. " + SafeErrors.message(e)));
        }
    }

        @PutMapping("/{documentKey}")
    public ResponseEntity<ApiResponse<StudentDocumentDto>> upsertDocument(
            @PathVariable Long studentId,
            @PathVariable String documentKey,
            @RequestBody StudentDocumentDto request) {
        // R2 + R4: only the document owner (or an admin) may upload or overwrite documents
        var user = authorizationService.requireSelfOrAdmin(studentId);
        auditLogger.record("DOCUMENT_UPLOAD", user, "PUT", "/api/scholarships/students/" + studentId + "/documents", "requested");
        try {
            StudentDocumentDto document = studentDocumentService.upsertDocument(
                studentId,
                documentKey,
                request
            );
            return ResponseEntity.ok(ApiResponse.success(document, "Student document saved"));
        } catch (Exception e) {
            log.error("Error saving student document: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Failed to save student document. " + SafeErrors.message(e)));
        }
    }

    @DeleteMapping("/{documentKey}")
    public ResponseEntity<ApiResponse<Void>> deleteDocument(
            @PathVariable Long studentId,
            @PathVariable String documentKey) {
        var user = authorizationService.requireSelfOrAdmin(studentId);
        auditLogger.record("DOCUMENT_DELETE", user, "DELETE", "/api/scholarships/students/" + studentId + "/documents", "requested");
        try {
            studentDocumentService.deleteDocument(studentId, documentKey);
            return ResponseEntity.ok(ApiResponse.success(null, "Student document removed"));
        } catch (Exception e) {
            log.error("Error removing student document: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Failed to remove student document. " + SafeErrors.message(e)));
        }
    }
}
