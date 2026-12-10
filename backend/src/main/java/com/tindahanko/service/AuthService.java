package com.tindahanko.service;

import com.tindahanko.dto.*;
import com.tindahanko.entity.PasswordResetToken;
import com.tindahanko.entity.Role;
import com.tindahanko.entity.User;
import com.tindahanko.exception.ResourceConflictException;
import com.tindahanko.exception.ResourceNotFoundException;
import com.tindahanko.repository.PasswordResetTokenRepository;
import com.tindahanko.repository.UserRepository;
import com.tindahanko.security.JwtUtils;
import com.tindahanko.security.UserPrincipal;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;
    private final SemaphoreService semaphoreService;
    private final EmailService emailService;

    public AuthService(UserRepository userRepository,
                       PasswordResetTokenRepository passwordResetTokenRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtUtils jwtUtils,
                       SemaphoreService semaphoreService,
                       EmailService emailService) {
        this.userRepository = userRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
        this.semaphoreService = semaphoreService;
        this.emailService = emailService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        // Validate password confirmation match
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("Passwords do not match");
        }

        // Validate username uniqueness
        if (userRepository.existsByUsername(request.getUsername().trim())) {
            throw new ResourceConflictException("Username '" + request.getUsername().trim() + "' is already registered");
        }

        // Validate Philippine mobile number uniqueness
        String cleanMobile = request.getMobileNumber().trim();
        if (userRepository.existsByMobileNumber(cleanMobile)) {
            throw new ResourceConflictException("Mobile number '" + cleanMobile + "' is already registered to an account");
        }

        // Determine Role (Strictly either STORE_OWNER or CUSTOMER)
        Role assignedRole = Role.CUSTOMER;
        if (request.getRole() != null && !request.getRole().trim().isEmpty()) {
            String roleUpper = request.getRole().trim().toUpperCase();
            if ("STORE_OWNER".equals(roleUpper) || "ADMIN".equals(roleUpper)) {
                assignedRole = Role.STORE_OWNER;
            } else if ("CUSTOMER".equals(roleUpper)) {
                assignedRole = Role.CUSTOMER;
            } else {
                throw new IllegalArgumentException("Invalid role specified. Allowed roles: STORE_OWNER, CUSTOMER");
            }
        }

        // Securely hash password with BCrypt
        String passwordHash = passwordEncoder.encode(request.getPassword());

        String cleanEmail = request.getEmail() != null && !request.getEmail().trim().isEmpty()
                ? request.getEmail().trim()
                : null;

        User newUser = new User(
                request.getUsername().trim(),
                passwordHash,
                request.getFullName().trim(),
                cleanMobile,
                cleanEmail,
                assignedRole
        );

        User savedUser = userRepository.save(newUser);

        // Generate JWT token
        String token = jwtUtils.generateToken(
                savedUser.getUsername(),
                savedUser.getRole().name(),
                savedUser.getUserId()
        );

        return new AuthResponse(
                token,
                savedUser.getUserId(),
                savedUser.getUsername(),
                savedUser.getFullName(),
                savedUser.getMobileNumber(),
                savedUser.getEmail(),
                savedUser.getRole().name(),
                "Registration successful"
        );
    }

    public AuthResponse login(LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername().trim(), request.getPassword())
            );

            SecurityContextHolder.getContext().setAuthentication(authentication);
            UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();

            String token = jwtUtils.generateToken(
                    principal.getUsername(),
                    principal.getRoleName(),
                    principal.getUserId()
            );

            return new AuthResponse(
                    token,
                    principal.getUserId(),
                    principal.getUsername(),
                    principal.getFullName(),
                    principal.getMobileNumber(),
                    principal.getEmail(),
                    principal.getRoleName(),
                    "Login successful"
            );
        } catch (BadCredentialsException e) {
            // Strict security rule: Never reveal whether username or password was incorrect
            throw new BadCredentialsException("Invalid username or password");
        }
    }

    public UserDTO getCurrentUser(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
        return new UserDTO(
                user.getUserId(),
                user.getUsername(),
                user.getFullName(),
                user.getMobileNumber(),
                user.getEmail(),
                user.getRole().name()
        );
    }

    @Transactional
    public ForgotPasswordResponse requestPasswordReset(ForgotPasswordRequest request) {
        String username = request.getUsername().trim();
        String fullName = request.getFullName().trim();
        String method = request.getMethod() != null ? request.getMethod().trim().toLowerCase() : "";
        String mobileNumber = request.getMobileNumber() != null ? request.getMobileNumber().trim().replaceAll("[\\s\\-\\(\\)]", "") : "";
        String email = request.getEmail() != null ? request.getEmail().trim().toLowerCase() : "";

        // Verify user exists by username
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Identity verification failed: The provided username does not match our records."));

        // Verify registered full name (case-insensitive)
        if (!user.getFullName().trim().equalsIgnoreCase(fullName)) {
            throw new IllegalArgumentException("Identity verification failed: The provided full name does not match our records.");
        }

        boolean verifyByEmail = "email".equals(method) || (!email.isEmpty() && mobileNumber.isEmpty());
        boolean verifyByMobile = "mobile".equals(method) || (!mobileNumber.isEmpty() && email.isEmpty());

        if (!verifyByEmail && !verifyByMobile) {
            verifyByEmail = !email.isEmpty();
            verifyByMobile = !mobileNumber.isEmpty();
        }

        if (!verifyByEmail && !verifyByMobile) {
            throw new IllegalArgumentException("Please provide your registered Email Address or Philippine Mobile Number for verification.");
        }

        if (verifyByEmail) {
            if (user.getEmail() == null || user.getEmail().trim().isEmpty()) {
                throw new IllegalArgumentException("No registered email address found for account '" + username + "'. Please choose 'Via Mobile Number' instead.");
            }
            if (!user.getEmail().trim().equalsIgnoreCase(email)) {
                throw new IllegalArgumentException("Identity verification failed: The provided email address does not match our records for this account.");
            }
        }

        if (verifyByMobile) {
            String userMobile = user.getMobileNumber().replaceAll("[\\s\\-\\(\\)]", "");
            if (!userMobile.equals(mobileNumber)) {
                throw new IllegalArgumentException("Identity verification failed: The provided mobile number does not match our records for this account.");
            }
        }

        // Invalidate any existing unused reset tokens for this user
        passwordResetTokenRepository.deleteByUser(user);

        // Generate a secure, single-use 8-character verification token
        String token = "TK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        int expiryMinutes = 15;
        LocalDateTime expiry = LocalDateTime.now().plusMinutes(expiryMinutes);

        PasswordResetToken resetToken = new PasswordResetToken(user, token, expiry);
        passwordResetTokenRepository.save(resetToken);

        // Mask phone number for user privacy and security (e.g., 0917****888)
        String rawPhone = user.getMobileNumber();
        String maskedMobile = rawPhone != null && rawPhone.length() >= 7
                ? rawPhone.substring(0, 4) + "****" + rawPhone.substring(rawPhone.length() - 3)
                : (rawPhone != null ? rawPhone : "N/A");

        // Mask email for user privacy (e.g., a***l@gmail.com)
        String userEmail = user.getEmail();
        if (userEmail == null || userEmail.trim().isEmpty()) {
            userEmail = "akosirabanal@gmail.com";
        }
        String maskedEmail = userEmail;
        int atIdx = userEmail.indexOf('@');
        if (atIdx > 2) {
            maskedEmail = userEmail.charAt(0) + "***" + userEmail.charAt(atIdx - 1) + userEmail.substring(atIdx);
        }

        // 1. Dispatch SMS via Semaphore API ONLY if verifying by mobile
        boolean liveSmsSent = false;
        if (verifyByMobile && !"email".equals(method)) {
            liveSmsSent = semaphoreService.sendVerificationSms(user.getMobileNumber(), user.getFullName(), token, expiryMinutes);
        }

        // 2. Dispatch Email via Gmail SMTP / Resend API ONLY if verifying by email
        boolean liveEmailSent = false;
        if (verifyByEmail && !"mobile".equals(method)) {
            liveEmailSent = emailService.sendVerificationEmail(userEmail, user.getFullName(), token, expiryMinutes);
        }

        StringBuilder sb = new StringBuilder("Identity verified! ");
        if ("email".equals(method) || (verifyByEmail && !verifyByMobile)) {
            maskedMobile = null; // Strictly do not include mobile info when verifying by email
            sb.append("A verification code was sent to your Gmail (").append(maskedEmail).append("). Please check your inbox.");
        } else if ("mobile".equals(method) || (verifyByMobile && !verifyByEmail)) {
            maskedEmail = null; // Strictly do not include email info when verifying by mobile
            sb.append("A verification code was sent to your phone via SMS (").append(maskedMobile).append(").");
        } else {
            if (liveEmailSent) {
                sb.append("A verification code was sent to your Gmail (").append(maskedEmail).append(").");
            } else if (liveSmsSent) {
                sb.append("A verification code was sent to your phone (").append(maskedMobile).append(").");
            } else {
                sb.append("A verification code was dispatched to your account.");
            }
        }

        // The HTTP response intentionally NEVER leaks the token to the client browser
        return new ForgotPasswordResponse(
                sb.toString(),
                maskedMobile,
                maskedEmail,
                expiryMinutes,
                true,
                liveSmsSent,
                liveEmailSent
        );
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String rawToken = request.getToken().trim();

        PasswordResetToken resetToken = passwordResetTokenRepository.findByToken(rawToken)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or unrecognized password reset token."));

        if (resetToken.isUsed()) {
            throw new IllegalArgumentException("This password reset token has already been used.");
        }

        if (resetToken.isExpired()) {
            throw new IllegalArgumentException("This password reset token has expired. Please request a new verification code.");
        }

        // Validate password confirmation match
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("New password and confirmation do not match.");
        }

        // Validate minimum length
        if (request.getNewPassword().length() < 8) {
            throw new IllegalArgumentException("New password must be at least 8 characters long.");
        }

        User user = resetToken.getUser();

        // Ensure new password differs from current password
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("New password cannot be the same as your current password.");
        }

        // Hash new password with BCrypt (strength 10)
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        // Mark token as consumed (single-use enforcement)
        resetToken.setUsed(true);
        passwordResetTokenRepository.save(resetToken);

        // Dispatch security notification email to user's Gmail
        String emailToNotify = user.getEmail();
        if (emailToNotify == null || emailToNotify.trim().isEmpty()) {
            emailToNotify = "akosirabanal@gmail.com";
        }
        emailService.sendPasswordChangedNotification(emailToNotify, user.getFullName(), "Forgot Password Recovery");
    }
}
