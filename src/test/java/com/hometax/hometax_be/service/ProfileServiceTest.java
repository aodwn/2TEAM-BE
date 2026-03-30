package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.dto.profile.ChangePasswordRequest;
import com.hometax.hometax_be.dto.profile.NotificationRequest;
import com.hometax.hometax_be.dto.profile.ProfileResponse;
import com.hometax.hometax_be.dto.profile.UpdateProfileRequest;
import com.hometax.hometax_be.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private ProfileService profileService;

    private User testUser;
    private final String LOGIN_ID = "testuser";

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .userLoginId(LOGIN_ID)
                .name("홍길동")
                .residentIdMasked("900101-*******")
                .email("hong@example.com")
                .phone("010-1234-5678")
                .address("서울특별시 강남구")
                .addressDetail("101호")
                .notifyEmail(true)
                .notifySms(false)
                .passwordHash("hashedPassword")
                .build();
    }

    @Test
    @DisplayName("프로필 조회 성공")
    void getProfile_Success() {
        when(userRepository.findByUserLoginId(LOGIN_ID)).thenReturn(Optional.of(testUser));

        ProfileResponse response = profileService.getProfile(LOGIN_ID);

        assertNotNull(response);
        assertEquals(testUser.getName(), response.getName());
        assertEquals(testUser.getEmail(), response.getEmail());
        verify(userRepository).findByUserLoginId(LOGIN_ID);
    }

    @Test
    @DisplayName("프로필 수정 성공")
    void updateProfile_Success() {
        when(userRepository.findByUserLoginId(LOGIN_ID)).thenReturn(Optional.of(testUser));
        UpdateProfileRequest request = new UpdateProfileRequest("김철수", "kim@example.com", "010-9876-5432", "경기도 수원시", "202호");

        profileService.updateProfile(LOGIN_ID, request);

        assertEquals("김철수", testUser.getName());
        assertEquals("kim@example.com", testUser.getEmail());
        verify(userRepository).save(testUser);
    }

    @Test
    @DisplayName("비밀번호 변경 성공")
    void changePassword_Success() {
        when(userRepository.findByUserLoginId(LOGIN_ID)).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("currentPass", "hashedPassword")).thenReturn(true);
        when(passwordEncoder.encode("newPass123!")).thenReturn("newHashedPassword");

        ChangePasswordRequest request = new ChangePasswordRequest("currentPass", "newPass123!", "newPass123!");

        profileService.changePassword(LOGIN_ID, request);

        assertEquals("newHashedPassword", testUser.getPasswordHash());
        verify(userRepository).save(testUser);
    }

    @Test
    @DisplayName("비밀번호 변경 실패 - 현재 비밀번호 불일치")
    void changePassword_WrongCurrentPassword() {
        when(userRepository.findByUserLoginId(LOGIN_ID)).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("wrongPass", "hashedPassword")).thenReturn(false);

        ChangePasswordRequest request = new ChangePasswordRequest("wrongPass", "newPass123!", "newPass123!");

        RuntimeException exception = assertThrows(RuntimeException.class, () -> 
            profileService.changePassword(LOGIN_ID, request)
        );

        assertEquals("현재 비밀번호가 올바르지 않습니다.", exception.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("알림 설정 수정 성공")
    void updateNotifications_Success() {
        when(userRepository.findByUserLoginId(LOGIN_ID)).thenReturn(Optional.of(testUser));
        NotificationRequest request = new NotificationRequest(false, true);

        profileService.updateNotifications(LOGIN_ID, request);

        assertFalse(testUser.isNotifyEmail());
        assertTrue(testUser.isNotifySms());
        verify(userRepository).save(testUser);
    }
}
