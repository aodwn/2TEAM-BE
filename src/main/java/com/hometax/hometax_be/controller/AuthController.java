package com.hometax.hometax_be.controller;

import com.hometax.hometax_be.dto.ApiResponse;
import com.hometax.hometax_be.dto.auth.AuthUserResponse;
import com.hometax.hometax_be.dto.auth.LoginRequest;
import com.hometax.hometax_be.dto.auth.SessionExtendResponse;
import com.hometax.hometax_be.service.AuthService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthUserResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpSession session) {

        try {
            AuthUserResponse response = authService.login(request, session);
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (RuntimeException e) {
            // NOTE: In a real app, use @RestControllerAdvice for better exception handling
            return ResponseEntity.status(401).body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<AuthUserResponse>> me(HttpSession session) {
        AuthUserResponse response = authService.getCurrentUser(session);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/session/extend")
    public ResponseEntity<ApiResponse<SessionExtendResponse>> extendSession(HttpSession session) {
        SessionExtendResponse response = authService.extendSession(session);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(HttpSession session) {
        authService.logout(session);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
