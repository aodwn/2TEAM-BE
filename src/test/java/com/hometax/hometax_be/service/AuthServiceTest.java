package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.dto.auth.AuthUserResponse;
import com.hometax.hometax_be.dto.auth.LoginRequest;
import com.hometax.hometax_be.dto.auth.SessionExtendResponse;
import com.hometax.hometax_be.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private HttpSession session;

    @InjectMocks
    private AuthService authService;

    @Test
    @DisplayName("로그인 성공")
    void loginSuccess() {
        // given
        LoginRequest request = new LoginRequest("testUser", "password");
        User user = User.builder()
                .userLoginId("testUser")
                .passwordHash("hashedPassword")
                .name("Test User")
                .build();

        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(user));
        given(passwordEncoder.matches("password", "hashedPassword")).willReturn(true);
        given(session.getMaxInactiveInterval()).willReturn(3600);

        // when
        AuthUserResponse response = authService.login(request, session);

        // then
        assertThat(response.getUserId()).isEqualTo("testUser");
        assertThat(response.getName()).isEqualTo("Test User");
        verify(session, times(3)).setAttribute(any(), any());
        verify(session).setAttribute("userId", "testUser");
        verify(session).setAttribute("userName", "Test User");
    }

    @Test
    @DisplayName("현재 사용자 조회 성공")
    void getCurrentUserSuccess() {
        // given
        given(session.getAttribute("userId")).willReturn("testUser");
        given(session.getAttribute("userName")).willReturn("Test User");
        given(session.getMaxInactiveInterval()).willReturn(3600);

        // when
        AuthUserResponse response = authService.getCurrentUser(session);

        // then
        assertThat(response.getUserId()).isEqualTo("testUser");
        assertThat(response.getName()).isEqualTo("Test User");
        assertThat(response.getSessionExpiresAt()).isNotNull();
    }

    @Test
    @DisplayName("세션 연장 성공")
    void extendSessionSuccess() {
        // given
        given(session.getMaxInactiveInterval()).willReturn(3600);

        // when
        SessionExtendResponse response = authService.extendSession(session);

        // then
        assertThat(response.getSessionExpiresAt()).isNotNull();
        verify(session, times(2)).getMaxInactiveInterval(); // once for calculateSessionExpiry, once for setMaxInactiveInterval parameter
        verify(session).setMaxInactiveInterval(3600);
    }

    @Test
    @DisplayName("로그인 실패 - 존재하지 않는 사용자")
    void loginFailUserNotFound() {
        // given
        LoginRequest request = new LoginRequest("nonExistent", "password");
        given(userRepository.findByUserLoginId("nonExistent")).willReturn(Optional.empty());

        // when & then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> authService.login(request, session));
        assertThat(exception.getMessage()).isEqualTo("아이디 또는 비밀번호가 올바르지 않습니다.");
    }

    @Test
    @DisplayName("로그인 실패 - 비밀번호 불일치")
    void loginFailPasswordMismatch() {
        // given
        LoginRequest request = new LoginRequest("testUser", "wrongPassword");
        User user = User.builder()
                .userLoginId("testUser")
                .passwordHash("hashedPassword")
                .build();

        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(user));
        given(passwordEncoder.matches("wrongPassword", "hashedPassword")).willReturn(false);

        // when & then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> authService.login(request, session));
        assertThat(exception.getMessage()).isEqualTo("아이디 또는 비밀번호가 올바르지 않습니다.");
    }

    @Test
    @DisplayName("로그아웃 성공")
    void logoutSuccess() {
        // when
        authService.logout(session);

        // then
        verify(session).invalidate();
    }
}
