package com.hometax.hometax_be.config;

import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) throws Exception {
        if (userRepository.findByUserLoginId("kimgooksae").isEmpty()) {
            User user = User.builder()
                    .userLoginId("kimgooksae")
                    .passwordHash(passwordEncoder.encode("password123"))
                    .name("김국세")
                    .residentIdMasked("******-*******")
                    .email("kimgooksae@example.com")
                    .phone("010-1234-5678")
                    .address("서울특별시 종로구 세종대로 209")
                    .addressDetail("정부서울청사")
                    .notifyEmail(true)
                    .notifySms(false)
                    .build();
            userRepository.save(user);
        }
    }
}
