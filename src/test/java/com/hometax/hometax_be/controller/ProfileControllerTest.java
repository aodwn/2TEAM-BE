package com.hometax.hometax_be.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hometax.hometax_be.dto.profile.ChangePasswordRequest;
import com.hometax.hometax_be.dto.profile.NotificationRequest;
import com.hometax.hometax_be.dto.profile.ProfileResponse;
import com.hometax.hometax_be.dto.profile.UpdateProfileRequest;
import com.hometax.hometax_be.service.ProfileService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false) // 보안 필터 비활성화하여 비즈니스 로직 테스트에 집중
class ProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProfileService profileService;

    @Autowired
    private ObjectMapper objectMapper;

    private final String LOGIN_ID = "testuser";

    @Test
    @DisplayName("프로필 조회 성공")
    void getProfile_Success() throws Exception {
        ProfileResponse response = ProfileResponse.builder()
                .name("홍길동")
                .email("hong@example.com")
                .build();

        when(profileService.getProfile(LOGIN_ID)).thenReturn(response);

        mockMvc.perform(get("/api/v1/profile")
                        .sessionAttr("userId", LOGIN_ID))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("홍길동"));
    }

    @Test
    @DisplayName("프로필 조회 실패 - 세션 없음")
    void getProfile_NoSession() throws Exception {
        mockMvc.perform(get("/api/v1/profile"))
                .andDo(print())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("세션이 만료되었습니다."));
    }

    @Test
    @DisplayName("프로필 수정 성공")
    void updateProfile_Success() throws Exception {
        UpdateProfileRequest request = new UpdateProfileRequest("김철수", "kim@example.com", "010-1234-5678", "서울", "101");

        mockMvc.perform(put("/api/v1/profile")
                        .sessionAttr("userId", LOGIN_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(profileService).updateProfile(eq(LOGIN_ID), any(UpdateProfileRequest.class));
    }

    @Test
    @DisplayName("비밀번호 변경 성공")
    void changePassword_Success() throws Exception {
        ChangePasswordRequest request = new ChangePasswordRequest("oldPass123!", "newPass123!", "newPass123!");

        mockMvc.perform(post("/api/v1/profile/password")
                        .sessionAttr("userId", LOGIN_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(profileService).changePassword(eq(LOGIN_ID), any(ChangePasswordRequest.class));
    }

    @Test
    @DisplayName("알림 설정 수정 성공")
    void updateNotifications_Success() throws Exception {
        NotificationRequest request = new NotificationRequest(true, false);

        mockMvc.perform(put("/api/v1/profile/notifications")
                        .sessionAttr("userId", LOGIN_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(profileService).updateNotifications(eq(LOGIN_ID), any(NotificationRequest.class));
    }
}
