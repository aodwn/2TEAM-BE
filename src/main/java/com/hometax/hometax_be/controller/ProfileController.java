package com.hometax.hometax_be.controller;

import com.hometax.hometax_be.dto.ApiResponse;
import com.hometax.hometax_be.dto.profile.ChangePasswordRequest;
import com.hometax.hometax_be.dto.profile.NotificationRequest;
import com.hometax.hometax_be.dto.profile.ProfileResponse;
import com.hometax.hometax_be.dto.profile.UpdateProfileRequest;
import com.hometax.hometax_be.service.ProfileService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping
    public ResponseEntity<ApiResponse<ProfileResponse>> getProfile(HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        ProfileResponse response = profileService.getProfile(userLoginId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<Void>> updateProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        profileService.updateProfile(userLoginId, request);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @PostMapping("/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        profileService.changePassword(userLoginId, request);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @PutMapping("/notifications")
    public ResponseEntity<ApiResponse<Void>> updateNotifications(
            @Valid @RequestBody NotificationRequest request,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        profileService.updateNotifications(userLoginId, request);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
