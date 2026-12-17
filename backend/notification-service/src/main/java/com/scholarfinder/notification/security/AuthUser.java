package com.scholarfinder.notification.security;

/**
 * Identity of the caller, taken only from a validated JWT (R2 / ISP-02).
 * Never built from path variables, request bodies or client headers.
 */
public record AuthUser(Long id, String email, String role, String institutionStatus) {

    public static final String REQUEST_ATTRIBUTE = "scholarfinder.authUser";

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean hasRole(String expected) {
        return expected != null && expected.equals(role);
    }

    public boolean isVerifiedInstitution() {
        return hasRole("INSTITUTION") && "VERIFIED".equals(institutionStatus);
    }
}
