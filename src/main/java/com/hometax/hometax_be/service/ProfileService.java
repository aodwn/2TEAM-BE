package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.dto.profile.ChangePasswordRequest;
import com.hometax.hometax_be.dto.profile.NotificationRequest;
import com.hometax.hometax_be.dto.profile.ProfileResponse;
import com.hometax.hometax_be.dto.profile.UpdateProfileRequest;
import com.hometax.hometax_be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(String userLoginId) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        return ProfileResponse.builder()
                .name(user.getName())
                .residentId(user.getResidentIdMasked())
                .email(user.getEmail())
                .phone(user.getPhone())
                .address(user.getAddress())
                .addressDetail(user.getAddressDetail())
                .notifyEmail(user.isNotifyEmail())
                .notifySms(user.isNotifySms())
                .build();
    }

    @Transactional
    public void updateProfile(String userLoginId, UpdateProfileRequest request) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setAddress(request.getAddress());
        user.setAddressDetail(request.getAddressDetail());

        userRepository.save(user);
    }

    @Transactional
    public void changePassword(String userLoginId, ChangePasswordRequest request) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new RuntimeException("현재 비밀번호가 올바르지 않습니다.");
        }

        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new RuntimeException("새 비밀번호와 비밀번호 확인이 일치하지 않습니다.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    @Transactional
    public void updateNotifications(String userLoginId, NotificationRequest request) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        user.setNotifyEmail(request.getNotifyEmail());
        user.setNotifySms(request.getNotifySms());

        userRepository.save(user);
    }
}
