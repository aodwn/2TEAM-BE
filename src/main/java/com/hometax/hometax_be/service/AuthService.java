package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.dto.auth.AuthUserResponse;
import com.hometax.hometax_be.dto.auth.LoginRequest;
import com.hometax.hometax_be.dto.auth.SessionExtendResponse;
import com.hometax.hometax_be.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    private static final String INVALID_CREDENTIALS_MSG = "아이디 또는 비밀번호가 올바르지 않습니다.";

    @Transactional(readOnly = true)
    public AuthUserResponse login(LoginRequest request, HttpSession session) {
        // 1. 사용자 조회
        User user = userRepository.findByUserLoginId(request.getUserId())
                .orElseThrow(() -> new RuntimeException(INVALID_CREDENTIALS_MSG));

        // 2. 비밀번호 검증
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new RuntimeException(INVALID_CREDENTIALS_MSG);
        }

        // 3. 인증 토큰 생성 및 컨텍스트 설정
        Authentication auth = new UsernamePasswordAuthenticationToken(
                user.getUserLoginId(),
                null,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);

        // 4. 세션에 정보 저장
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, SecurityContextHolder.getContext());
        session.setAttribute("userId", user.getUserLoginId());
        session.setAttribute("userName", user.getName());

        // 5. 응답 반환
        return AuthUserResponse.builder()
                .userId(user.getUserLoginId())
                .name(user.getName())
                .sessionExpiresAt(calculateSessionExpiry(session))
                .build();
    }

    public AuthUserResponse getCurrentUser(HttpSession session) {
        String userId = (String) session.getAttribute("userId");
        String name = (String) session.getAttribute("userName");

        if (userId == null || name == null) {
            // 세션에 정보가 없는 경우 SecurityContext에서 보완 (필요 시)
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !auth.getPrincipal().equals("anonymousUser")) {
                userId = auth.getName();
                // DB 조회 필요할 수 있으나, 로그인 시 세션에 저장하는 것을 권장하므로 여기서는 우선 세션 값 위주로 처리
            }
        }

        return AuthUserResponse.builder()
                .userId(userId)
                .name(name)
                .sessionExpiresAt(calculateSessionExpiry(session))
                .build();
    }

    public SessionExtendResponse extendSession(HttpSession session) {
        // 1. 세션 만료 시간 갱신 (기존 interval 유지하면서 갱신)
        session.setMaxInactiveInterval(session.getMaxInactiveInterval());

        // 2. 새 만료 시간 계산 및 응답 반환
        return SessionExtendResponse.builder()
                .sessionExpiresAt(calculateSessionExpiry(session))
                .build();
    }

    public void logout(HttpSession session) {
        // 1. Spring Security 컨텍스트 초기화
        SecurityContextHolder.clearContext();

        // 2. 세션 무효화
        if (session != null) {
            session.invalidate();
        }
    }

    private String calculateSessionExpiry(HttpSession session) {
        return LocalDateTime.now()
                .plusSeconds(session.getMaxInactiveInterval())
                .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }
}
