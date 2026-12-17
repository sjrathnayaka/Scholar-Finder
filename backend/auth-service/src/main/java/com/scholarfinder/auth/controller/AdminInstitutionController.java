package com.scholarfinder.auth.controller;

import com.scholarfinder.auth.dto.response.ApiResponse;
import com.scholarfinder.auth.dto.response.AuthResponse;
import com.scholarfinder.auth.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * R5 / ISP-05: admin-only institution verification. Only an admin can move an institution
 * between PENDING, VERIFIED, REJECTED and SUSPENDED, and every decision records a reason.
 */
@RestController
@RequestMapping("/api/auth/admin/institutions")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminInstitutionController {

    private final AuthService authService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AuthResponse.UserDto>>> list(
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(ApiResponse.success("Institutions retrieved", authService.listInstitutions(status)));
    }

    @PutMapping("/{institutionUserId}/status")
    public ResponseEntity<ApiResponse<AuthResponse.UserDto>> updateStatus(
            @PathVariable Long institutionUserId,
            @Valid @RequestBody StatusRequest request,
            @AuthenticationPrincipal UserDetails admin) {
        AuthResponse.UserDto updated = authService.updateInstitutionStatus(
                institutionUserId, request.getStatus(), request.getReason(), admin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Institution status updated", updated));
    }

    @Data
    public static class StatusRequest {
        @NotBlank
        private String status;

        @NotBlank
        @Size(max = 500)
        private String reason;
    }
}
