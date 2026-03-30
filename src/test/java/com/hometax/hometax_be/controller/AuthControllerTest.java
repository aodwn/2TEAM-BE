package com.hometax.hometax_be.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hometax.hometax_be.dto.auth.AuthUserResponse;
import com.hometax.hometax_be.dto.auth.LoginRequest;
import com.hometax.hometax_be.dto.auth.SessionExtendResponse;
import com.hometax.hometax_be.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    private MockMvc mockMvc;

    private ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private AuthService authService;

    @InjectMocks
    private AuthController authController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(authController).build();
    }

    @Test
    @DisplayName("로그인 API 성공")
    void loginApiSuccess() throws Exception {
        // given
        LoginRequest request = new LoginRequest("testUser", "password");
        AuthUserResponse response = AuthUserResponse.builder()
                .userId("testUser")
                .name("Test User")
                .sessionExpiresAt("2026-03-29T15:30:00")
                .build();

        given(authService.login(any(), any())).willReturn(response);

        // when & then
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value("testUser"))
                .andExpect(jsonPath("$.data.name").value("Test User"));
    }

    @Test
    @DisplayName("현재 사용자 조회 API 성공")
    void meApiSuccess() throws Exception {
        // given
        AuthUserResponse response = AuthUserResponse.builder()
                .userId("testUser")
                .name("Test User")
                .sessionExpiresAt("2026-03-29T15:30:00")
                .build();

        given(authService.getCurrentUser(any())).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value("testUser"))
                .andExpect(jsonPath("$.data.name").value("Test User"));
    }

    @Test
    @DisplayName("세션 연장 API 성공")
    void extendSessionApiSuccess() throws Exception {
        // given
        SessionExtendResponse response = SessionExtendResponse.builder()
                .sessionExpiresAt("2026-03-29T16:30:00")
                .build();

        given(authService.extendSession(any())).willReturn(response);

        // when & then
        mockMvc.perform(post("/api/v1/auth/session/extend"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.sessionExpiresAt").value("2026-03-29T16:30:00"));
    }

    @Test
    @DisplayName("로그인 API 실패 - 401 반환")
    void loginApiFail() throws Exception {
        // given
        LoginRequest request = new LoginRequest("testUser", "wrongPassword");
        given(authService.login(any(), any())).willThrow(new RuntimeException("아이디 또는 비밀번호가 올바르지 않습니다."));

        // when & then
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 올바르지 않습니다."));
    }

    @Test
    @DisplayName("로그아웃 API 성공")
    void logoutApiSuccess() throws Exception {
        // when & then
        mockMvc.perform(post("/api/v1/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(authService).logout(any());
    }
}
