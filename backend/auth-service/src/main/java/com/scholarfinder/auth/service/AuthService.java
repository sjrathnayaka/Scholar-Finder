package com.scholarfinder.auth.service;

import com.scholarfinder.auth.dto.request.ForgotPasswordRequest;
import com.scholarfinder.auth.dto.request.LoginRequest;
import com.scholarfinder.auth.dto.request.RefreshTokenRequest;
import com.scholarfinder.auth.dto.request.RegisterRequest;
import com.scholarfinder.auth.dto.request.ResetPasswordRequest;
import com.scholarfinder.auth.dto.request.StudentAccountRecoveryRequest;
import com.scholarfinder.auth.dto.response.AuthResponse;
import com.scholarfinder.auth.dto.response.ForgotPasswordResponse;
import com.scholarfinder.auth.entity.RefreshToken;
import com.scholarfinder.auth.entity.Role;
import com.scholarfinder.auth.entity.User;
import com.scholarfinder.auth.exception.AuthException;
import com.scholarfinder.auth.repository.RefreshTokenRepository;
import com.scholarfinder.auth.repository.UserRepository;
import com.scholarfinder.auth.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private static final int DEFAULT_REFRESH_TOKEN_DAYS = 7;
    private static final int REMEMBER_ME_REFRESH_TOKEN_DAYS = 30;
    private static final int PASSWORD_RESET_TOKEN_MINUTES = 15;
    private static final int MAX_FAILED_LOGINS = 5;
    private static final int LOCKOUT_MINUTES = 15;
    private static final int MAX_RESET_ATTEMPTS = 5;
    private static final String GENERIC_LOGIN_ERROR = "Invalid email or password";
    private static final String INSTITUTION_PENDING = "PENDING";
    private static final int MAX_PROFILE_PICTURE_LENGTH = 1_500_000;
    private static final SecureRandom PASSWORD_RESET_CODE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuthenticationManager authenticationManager;
    private final PasswordResetEmailService passwordResetEmailService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        // Validate passwords match
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new AuthException("Passwords do not match");
        }

        // Check if email already exists
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new AuthException("Email is already registered");
        }

        // R2 / ISP-02: roles are never chosen freely by the caller. Public sign-up can only
        // create STUDENT or INSTITUTION accounts; admin accounts are created by an admin.
        Role requestedRole = request.getRole() == null ? Role.STUDENT : request.getRole();
        if (requestedRole == Role.ADMIN) {
            throw new AuthException("Admin accounts cannot be created through public registration");
        }

        // Create new user
        User user = User.builder()
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(requestedRole)
                // R5 / ISP-05: new institutions start as PENDING until an admin verifies them
                .institutionStatus(requestedRole == Role.INSTITUTION ? INSTITUTION_PENDING : null)
                .isActive(true)
                .isVerified(false)
                .verificationToken(UUID.randomUUID().toString())
                .build();

        user = userRepository.save(user);
        log.info("New user registered: {} with role: {}", user.getEmail(), user.getRole());

        // Generate tokens
        String accessToken = issueAccessToken(user);
        String refreshToken = createRefreshToken(user);

        return buildAuthResponse(user, accessToken, refreshToken);
    }

    @Transactional
    public AuthResponse registerOrRecoverStudent(RegisterRequest request) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new AuthException("Passwords do not match");
        }

        if (request.getRole() != null && request.getRole() != Role.STUDENT) {
            throw new AuthException("Only student accounts can use this registration flow");
        }

        // R1 / ISP-01: an existing account is never taken over by re-registering.
        // The owner must sign in or use the password reset flow instead.
        if (userRepository.findByEmailIgnoreCase(request.getEmail().trim()).isPresent()) {
            throw new AuthException("This email is already registered. Please sign in or reset your password.");
        }

        User user = User.builder()
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.STUDENT)
                .isActive(true)
                .isVerified(false)
                .verificationToken(UUID.randomUUID().toString())
                .lastLogin(LocalDateTime.now())
                .build();

        user = userRepository.save(user);

        String accessToken = issueAccessToken(user);
        String refreshToken = createRefreshToken(user);

        log.info("Student account ready for email: {}", user.getEmail());
        return buildAuthResponse(user, accessToken, refreshToken);
    }

    @Transactional(noRollbackFor = AuthException.class)
    public AuthResponse login(LoginRequest request) {
        String email = request.getEmail().trim();
        User existing = userRepository.findByEmailIgnoreCase(email).orElse(null);

        // R1 / ISP-01: temporary lockout after repeated failures. The same generic message is
        // returned for unknown accounts, wrong passwords and locked accounts (no enumeration).
        if (existing != null && existing.getLockedUntil() != null
                && LocalDateTime.now().isBefore(existing.getLockedUntil())) {
            log.warn("SECURITY_AUDIT event=LOGIN_BLOCKED_LOCKED userId={}", existing.getId());
            throw new AuthException(GENERIC_LOGIN_ERROR);
        }

        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.getPassword()));
        } catch (BadCredentialsException e) {
            registerFailedLogin(existing);
            throw new AuthException(GENERIC_LOGIN_ERROR);
        }

        User user = existing != null ? existing : userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AuthException(GENERIC_LOGIN_ERROR));

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new AuthException("Account is deactivated. Please contact support.");
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setLastLogin(LocalDateTime.now());
        userRepository.save(user);

        String accessToken = issueAccessToken(user);
        String refreshToken = createRefreshToken(user, Boolean.TRUE.equals(request.getRememberMe()));

        log.info("SECURITY_AUDIT event=LOGIN_SUCCESS userId={}", user.getId());
        return buildAuthResponse(user, accessToken, refreshToken);
    }

    private void registerFailedLogin(User user) {
        if (user == null) {
            log.warn("SECURITY_AUDIT event=LOGIN_FAILED userId=unknown");
            return;
        }
        int attempts = (user.getFailedLoginAttempts() == null ? 0 : user.getFailedLoginAttempts()) + 1;
        user.setFailedLoginAttempts(attempts);
        if (attempts >= MAX_FAILED_LOGINS) {
            user.setLockedUntil(LocalDateTime.now().plusMinutes(LOCKOUT_MINUTES));
            user.setFailedLoginAttempts(0);
            log.warn("SECURITY_AUDIT event=ACCOUNT_LOCKED userId={} minutes={}", user.getId(), LOCKOUT_MINUTES);
        } else {
            log.warn("SECURITY_AUDIT event=LOGIN_FAILED userId={} attempts={}", user.getId(), attempts);
        }
        userRepository.save(user);
    }

    /**
     * R1 / ISP-01: the old flow set a new password using only an email address, which allowed
     * anyone to take over a student account. Recovery must now go through the emailed reset code.
     */
    public AuthResponse recoverStudentAccount(StudentAccountRecoveryRequest request) {
        log.warn("SECURITY_AUDIT event=RECOVERY_BLOCKED reason=email_only_recovery_disabled");
        throw new AuthException("Account recovery now requires a reset code. Please use 'Forgot password'.");
    }

    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        String email = request.getEmail().trim().toLowerCase();

        return userRepository.findByEmailIgnoreCase(email)
                .filter(user -> Boolean.TRUE.equals(user.getIsActive()))
                .map(user -> {
                    String resetToken = generateResetCode();
                    LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(PASSWORD_RESET_TOKEN_MINUTES);

                    // R1 / ISP-01: only a hash of the code is stored; it works once and expires in 15 minutes
                    user.setResetPasswordToken(hashResetCode(resetToken));
                    user.setResetAttempts(0);
                    user.setResetPasswordExpires(expiresAt);
                    userRepository.save(user);

                    String recipientEmail = user.getEmail().trim();
                    passwordResetEmailService.sendResetCode(recipientEmail, resetToken, expiresAt);

                    log.info("Password reset code generated and emailed for {}", recipientEmail);
                    return ForgotPasswordResponse.builder()
                            .expiresAt(expiresAt)
                            .build();
                })
                .orElseGet(() -> {
                    log.info("Password reset requested for non-existent or inactive account: {}", email);
                    return ForgotPasswordResponse.builder().build();
                });
    }

    private String generateResetCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String code = String.format(Locale.ROOT, "%06d", PASSWORD_RESET_CODE_RANDOM.nextInt(1_000_000));
            if (userRepository.findByResetPasswordToken(hashResetCode(code)).isEmpty()) {
                return code;
            }
        }

        return UUID.randomUUID().toString();
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new AuthException("Passwords do not match");
        }

        String submittedCode = request.getToken() == null ? "" : request.getToken().trim();
        User user = userRepository.findByResetPasswordToken(hashResetCode(submittedCode))
                .orElseThrow(() -> {
                    log.warn("SECURITY_AUDIT event=RESET_CODE_INVALID");
                    return new AuthException("Invalid or expired password reset code");
                });

        if (user.getResetPasswordExpires() == null ||
                LocalDateTime.now().isAfter(user.getResetPasswordExpires())) {
            user.setResetPasswordToken(null);
            user.setResetPasswordExpires(null);
            userRepository.save(user);
            throw new AuthException("Invalid or expired password reset code");
        }

        if (!user.getIsActive()) {
            throw new AuthException("Account is deactivated. Please contact support.");
        }

        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setIsVerified(true);
        user.setResetPasswordToken(null);
        user.setResetPasswordExpires(null);
        user.setResetAttempts(0);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        // all existing sessions are ended after a password reset
        refreshTokenRepository.deleteByUser(user);
        userRepository.save(user);

        log.info("Password reset completed for user: {}", user.getEmail());
    }

    @Transactional
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(request.getRefreshToken())
                .orElseThrow(() -> new AuthException("Invalid refresh token"));

        if (refreshToken.isExpired()) {
            refreshTokenRepository.delete(refreshToken);
            throw new AuthException("Refresh token has expired. Please login again.");
        }

        User user = refreshToken.getUser();

        // Delete old refresh token
        refreshTokenRepository.delete(refreshToken);

        // Generate new tokens
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            refreshTokenRepository.deleteByUser(user);
            throw new AuthException("Account is deactivated. Please contact support.");
        }
        String newAccessToken = issueAccessToken(user);
        boolean rememberMeSession = refreshToken.getExpiresAt()
                .isAfter(LocalDateTime.now().plusDays(DEFAULT_REFRESH_TOKEN_DAYS));
        String newRefreshToken = createRefreshToken(user, rememberMeSession);

        log.info("Token refreshed for user: {}", user.getEmail());

        return buildAuthResponse(user, newAccessToken, newRefreshToken);
    }

    @Transactional
    public void logout(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new AuthException("User not found"));

        // Delete all refresh tokens for this user
        refreshTokenRepository.deleteByUser(user);

        log.info("User logged out: {}", email);
    }

    @Transactional
    public void verifyEmail(String token) {
        User user = userRepository.findByVerificationToken(token)
                .orElseThrow(() -> new AuthException("Invalid verification token"));

        user.setIsVerified(true);
        user.setVerificationToken(null);
        userRepository.save(user);

        log.info("Email verified for user: {}", user.getEmail());
    }

    public User getCurrentUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AuthException("User not found"));
    }

    @Transactional
    public AuthResponse.UserDto updateProfilePicture(String email, String profilePictureUrl) {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AuthException("User not found"));

        String normalizedPicture = normalizeProfilePicture(profilePictureUrl);
        user.setProfilePictureUrl(normalizedPicture);
        User saved = userRepository.save(user);

        log.info("Profile picture updated for user: {}", saved.getEmail());
        return buildUserDto(saved);
    }

    private String normalizeProfilePicture(String profilePictureUrl) {
        if (profilePictureUrl == null || profilePictureUrl.isBlank()) {
            return null;
        }

        String value = profilePictureUrl.trim();
        if (value.length() > MAX_PROFILE_PICTURE_LENGTH) {
            throw new AuthException("Profile picture must be smaller than 1 MB");
        }

        String lower = value.toLowerCase(Locale.ROOT);
        boolean isSupportedDataUrl =
                lower.startsWith("data:image/png;base64,") ||
                lower.startsWith("data:image/jpeg;base64,") ||
                lower.startsWith("data:image/jpg;base64,") ||
                lower.startsWith("data:image/webp;base64,") ||
                lower.startsWith("data:image/gif;base64,");
        boolean isRemoteUrl = lower.startsWith("https://") || lower.startsWith("http://");

        if (!isSupportedDataUrl && !isRemoteUrl) {
            throw new AuthException("Profile picture must be a JPG, PNG, WebP, or GIF image");
        }

        return value;
    }

    public boolean validateToken(String token) {
        return jwtTokenProvider.validateToken(token);
    }

    private String createRefreshToken(User user) {
        return createRefreshToken(user, false);
    }

    private String createRefreshToken(User user, boolean rememberMe) {
        // Delete existing refresh tokens for this user (optional - for single session)
        // refreshTokenRepository.deleteByUser(user);

        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .token(UUID.randomUUID().toString())
                .expiresAt(LocalDateTime.now().plusDays(
                        rememberMe ? REMEMBER_ME_REFRESH_TOKEN_DAYS : DEFAULT_REFRESH_TOKEN_DAYS
                ))
                .build();

        refreshTokenRepository.save(refreshToken);
        return refreshToken.getToken();
    }

    /**
     * Access tokens carry the user id, role and (for institutions) verification status so that
     * other services can authorise requests without trusting client-supplied ids (R2 / ISP-02).
     */
    private String issueAccessToken(User user) {
        java.util.Map<String, Object> claims = new java.util.HashMap<>();
        claims.put("uid", user.getId());
        claims.put("role", user.getRole().name());
        if (user.getRole() == Role.INSTITUTION) {
            claims.put("instStatus", user.getInstitutionStatus() == null ? INSTITUTION_PENDING : user.getInstitutionStatus());
        }
        return jwtTokenProvider.generateToken(claims, user.getEmail());
    }

    private static String hashResetCode(String code) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(code.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    // ---------- R5 / ISP-05: institution verification (admin only) ----------

    public java.util.List<AuthResponse.UserDto> listInstitutions(String status) {
        java.util.List<User> users = (status == null || status.isBlank())
                ? userRepository.findByRole(Role.INSTITUTION)
                : userRepository.findByRoleAndInstitutionStatus(Role.INSTITUTION, status.trim().toUpperCase(Locale.ROOT));
        return users.stream().map(this::buildUserDto).toList();
    }

    @Transactional
    public AuthResponse.UserDto updateInstitutionStatus(Long institutionUserId, String status, String note,
                                                        String adminEmail) {
        String newStatus = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!java.util.Set.of("PENDING", "VERIFIED", "REJECTED", "SUSPENDED").contains(newStatus)) {
            throw new AuthException("Status must be PENDING, VERIFIED, REJECTED or SUSPENDED");
        }
        if (note == null || note.isBlank()) {
            throw new AuthException("A reason is required for every verification decision");
        }
        User admin = userRepository.findByEmailIgnoreCase(adminEmail)
                .orElseThrow(() -> new AuthException("Admin not found"));
        User institution = userRepository.findById(institutionUserId)
                .filter(u -> u.getRole() == Role.INSTITUTION)
                .orElseThrow(() -> new AuthException("Institution not found"));

        String previous = institution.getInstitutionStatus();
        institution.setInstitutionStatus(newStatus);
        institution.setInstitutionReviewedBy(admin.getId());
        institution.setInstitutionReviewedAt(LocalDateTime.now());
        institution.setInstitutionReviewNote(note.trim().length() > 500 ? note.trim().substring(0, 500) : note.trim());
        userRepository.save(institution);
        // Existing sessions are ended so the new status takes effect immediately
        refreshTokenRepository.deleteByUser(institution);

        log.info("SECURITY_AUDIT event=INSTITUTION_STATUS_CHANGED institutionId={} from={} to={} adminId={}",
                institution.getId(), previous, newStatus, admin.getId());
        return buildUserDto(institution);
    }

    private AuthResponse buildAuthResponse(User user, String accessToken, String refreshToken) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getJwtExpiration())
                .user(buildUserDto(user))
                .build();
    }

    private AuthResponse.UserDto buildUserDto(User user) {
        return AuthResponse.UserDto.builder()
                .id(user.getId())
                .email(user.getEmail())
                .role(user.getRole())
                .isVerified(user.getIsVerified())
                .profilePictureUrl(user.getProfilePictureUrl())
                .institutionStatus(user.getInstitutionStatus())
                .build();
    }
}
