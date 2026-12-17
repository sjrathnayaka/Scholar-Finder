# Scholar-Finder security controls (IS 4660, Group 15)

| Risk | Control | Owner | Where in the code |
|---|---|---|---|
| R1 Account takeover | Lockout after 5 failed sign-ins (15 min), generic sign-in errors, BCrypt cost 12, 10+ character passwords, 15-minute access tokens, hashed single-use reset codes (15 min), email-only recovery removed, stricter rate limit on auth endpoints | Jayaweera P. K. P. | `auth-service/.../service/AuthService.java`, `config/SecurityConfig.java`, `api-gateway/.../RateLimitFilter.java` |
| R2 Broken access control | Token validation in every service, deny-by-default `AccessPolicy`, central `AuthorizationService` (owner/tenant/admin checks), identity only from the token (`X-User-Id` overwritten), admins cannot self-register | Amri B. M. M. | `*/security/JwtAuthenticationFilter.java`, `*/security/AuthorizationService.java`, `*/security/AccessPolicy.java`, scholarship controllers |
| R3 Injection and unsafe input | Parameterised queries, role field ignored at sign-up, generic error messages (`SafeErrors`), security headers at the gateway, page-size caps | Muski T. M. A. | `scholarship-service/.../support/SafeErrors.java`, `api-gateway/src/main/resources/application.yml` |
| R4 Malicious or exposed documents | PDF/JPG/PNG only (checked by file signature), 5 MB limit, 10 files per student, file names sanitised, client file type ignored, documents only released to their owner | Rathnayaka S. J. | `scholarship-service/.../service/StudentDocumentService.java`, `StudentDocumentController.java` |
| R5 Fake institution / tampering | Institutions start as PENDING; admin-only verification with reason; status in the token; institution features need VERIFIED; scholarship change history | Liyanagunawardhana L. U. | `auth-service/.../controller/AdminInstitutionController.java`, `scholarship-service/.../service/ScholarshipChangeService.java` |
| R6 API abuse / untraceable events | Gateway rate limiting (HTTP 429), append-only `audit_events` table, admin security-events view, structured `SECURITY_AUDIT` logs | Ashfa M. A. F. | `api-gateway/.../RateLimitFilter.java`, `scholarship-service/.../security/SecurityAuditLogger.java`, `AuditController.java` |

## Running locally

1. Copy `backend/.env.example` to `backend/.env` and set `JWT_SECRET` (`openssl rand -base64 64 | tr -d '\n'`).
2. `cd backend && docker compose up -d --build`
3. Existing databases: run `backend/migrations/2026-12-17-security-controls.sql` once.
4. New institutions are `PENDING`. An admin verifies them with
   `PUT /api/auth/admin/institutions/{id}/status` and body `{"status":"VERIFIED","reason":"..."}`.

## Security testing in the pipeline

- **SonarQube** (`.github/workflows/sonarqube.yml`): runs on every push and pull request. Download the `sonarqube-report` artifact for the HTML/CSV report.
- **OWASP ZAP** (`.github/workflows/zap-dast.yml`): starts the stack and runs a baseline scan of the frontend and an API scan of the gateway. Download the `zap-reports` artifact.
