## What does this change do?

<!-- Short description, and which risk/control it relates to (R1–R6). -->

## Security review checklist (reviewer completes)

- [ ] **R1 Authentication:** no passwords, tokens or reset codes are logged or returned; new sign-in paths use the lockout and generic errors
- [ ] **R2 Access control:** every new endpoint that takes an id calls `AuthorizationService` (owner or admin); identity comes from the token, never from the body, path or `X-User-Id`
- [ ] **R3 Input:** request fields are validated on the server; no string-built queries; errors returned to clients are generic
- [ ] **R4 Files:** uploads go through type, size and signature checks; files are never served from a public link
- [ ] **R5 Integrity:** only verified institutions/admins can change scholarships; changes are recorded in the history
- [ ] **R6 Logging and abuse:** sensitive actions write an audit event; list endpoints are capped at 50 results
- [ ] **Secrets:** no keys, passwords or tokens in code or config (use environment variables)
- [ ] SonarQube workflow passed with no new Blocker/Critical issues or unreviewed security hotspots

Reviewed by: <!-- @member -->
