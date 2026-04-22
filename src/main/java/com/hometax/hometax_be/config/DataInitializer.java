package com.hometax.hometax_be.config;

import com.hometax.hometax_be.domain.entity.AdjustmentProgress;
import com.hometax.hometax_be.domain.entity.PaymentHistory;
import com.hometax.hometax_be.domain.entity.PaymentSchedule;
import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.repository.AdjustmentProgressRepository;
import com.hometax.hometax_be.repository.PaymentHistoryRepository;
import com.hometax.hometax_be.repository.PaymentScheduleRepository;
import com.hometax.hometax_be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Configuration
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final AdjustmentProgressRepository adjustmentProgressRepository;
    private final PaymentScheduleRepository paymentScheduleRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) throws Exception {
        User user = userRepository.findByUserLoginId("kimgooksae").orElseGet(() -> {
            User newUser = User.builder()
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
            return userRepository.save(newUser);
        });

        adjustmentProgressRepository.findByUserAndTaxYear(user, 2024)
                .orElseGet(() -> adjustmentProgressRepository.save(
                        AdjustmentProgress.builder()
                                .user(user)
                                .taxYear(2024)
                                .currentStep(1)
                                .totalSteps(4)
                                .build()));

        if (paymentScheduleRepository.count() == 0) {
            paymentScheduleRepository.save(PaymentSchedule.builder()
                    .user(user)
                    .badge("default")
                    .badgeLabel("기한임박")
                    .taxName("2026년 1기 부가가치세")
                    .taxPeriod("2026.01.01 ~ 2026.03.31")
                    .deadline(LocalDate.now().plusDays(3))
                    .amount(1250000L)
                    .isPaid(false)
                    .build());

            paymentScheduleRepository.save(PaymentSchedule.builder()
                    .user(user)
                    .badge("new")
                    .badgeLabel("환급예정")
                    .taxName("2025년 귀속 종합소득세")
                    .taxPeriod("2025.01.01 ~ 2025.12.31")
                    .deadline(LocalDate.now().plusDays(60))
                    .amount(null)
                    .isPaid(false)
                    .build());

            paymentScheduleRepository.save(PaymentSchedule.builder()
                    .user(user)
                    .badge("import")
                    .badgeLabel("예정")
                    .taxName("2026년 3월분 원천세")
                    .taxPeriod("2026.03.01 ~ 2026.03.31")
                    .deadline(LocalDate.now().plusDays(10))
                    .amount(450000L)
                    .isPaid(false)
                    .build());
        }

        if (paymentHistoryRepository.count() == 0) {
            paymentHistoryRepository.save(PaymentHistory.builder()
                    .user(user)
                    .paymentNo("PAY-2026-00001")
                    .paymentType("납부")
                    .badgeLabel("납부")
                    .taxName("2026년 2월분 원천세")
                    .amount(420000L)
                    .status("납부완료")
                    .paymentMethod("계좌이체")
                    .paidAt(LocalDateTime.now().minusDays(20))
                    .actedAt(LocalDate.now().minusDays(20))
                    .build());

            paymentHistoryRepository.save(PaymentHistory.builder()
                    .user(user)
                    .paymentNo("REP-2026-00002")
                    .paymentType("신고")
                    .badgeLabel("신고")
                    .taxName("2025년 2기 부가가치세")
                    .amount(null)
                    .status("신고완료")
                    .actedAt(LocalDate.now().minusDays(45))
                    .build());
        }
    }
}
