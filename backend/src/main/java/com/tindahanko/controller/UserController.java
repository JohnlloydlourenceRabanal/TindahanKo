package com.tindahanko.controller;

import com.tindahanko.dto.ChangePasswordRequest;
import com.tindahanko.dto.MessageResponse;
import com.tindahanko.dto.ProfileResponse;
import com.tindahanko.dto.ProfileUpdateRequest;
import com.tindahanko.security.UserPrincipal;
import com.tindahanko.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/profile")
    public ResponseEntity<ProfileResponse> getProfile(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(userService.getProfile(principal.getUserId()));
    }

    @GetMapping("/{userId}/profile")
    public ResponseEntity<ProfileResponse> getProfileById(
            @PathVariable Long userId,
            @AuthenticationPrincipal UserPrincipal principal) {
        enforceSelfOwnership(principal, userId);
        return ResponseEntity.ok(userService.getProfile(userId));
    }

    @PutMapping("/profile")
    public ResponseEntity<ProfileResponse> updateProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ProfileUpdateRequest request) {
        if (principal == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(userService.updateProfile(principal.getUserId(), request));
    }

    @PutMapping("/{userId}/profile")
    public ResponseEntity<ProfileResponse> updateProfileById(
            @PathVariable Long userId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ProfileUpdateRequest request) {
        enforceSelfOwnership(principal, userId);
        return ResponseEntity.ok(userService.updateProfile(userId, request));
    }

    @PostMapping("/change-password")
    public ResponseEntity<MessageResponse> changePassword(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request) {
        if (principal == null) {
            return ResponseEntity.status(401).build();
        }
        userService.changePassword(principal.getUserId(), request);
        return ResponseEntity.ok(MessageResponse.ok("Password has been changed successfully."));
    }

    @PostMapping("/{userId}/change-password")
    public ResponseEntity<MessageResponse> changePasswordById(
            @PathVariable Long userId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request) {
        enforceSelfOwnership(principal, userId);
        userService.changePassword(userId, request);
        return ResponseEntity.ok(MessageResponse.ok("Password has been changed successfully."));
    }

    private void enforceSelfOwnership(UserPrincipal principal, Long targetUserId) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication is required.");
        }
        if (!principal.getUserId().equals(targetUserId)) {
            throw new AccessDeniedException("Access denied: You cannot view or modify another user's account record.");
        }
    }
}
