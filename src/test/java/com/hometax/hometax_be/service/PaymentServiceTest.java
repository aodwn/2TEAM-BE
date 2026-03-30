package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.PaymentHistory;
import com.hometax.hometax_be.domain.entity.PaymentSchedule;
import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.payment.*;
import com.hometax.hometax_be.repository.PaymentHistoryRepository;
import com.hometax.hometax_be.repository.PaymentScheduleRepository;
import com.hometax.hometax_be.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentScheduleRepository paymentScheduleRepository;
    @Mock
    private PaymentHistoryRepository paymentHistoryRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private PaymentService paymentService;

    @Test
    @DisplayName("납부 요약 정보 조회 성공")
    void getSummarySuccess() {
        // given
        Long userId = 1L;
        given(paymentScheduleRepository.countUpcomingDeadlines(eq(userId), any())).willReturn(2);
        given(paymentScheduleRepository.sumAmountDue(userId)).willReturn(500000L);
        given(paymentHistoryRepository.countCompletedThisMonth(eq(userId), any(), any())).willReturn(3);

        // when
        PaymentSummaryResponse response = paymentService.getSummary(userId);

        // then
        assertThat(response.getUpcomingDeadlineCount()).isEqualTo(2);
        assertThat(response.getAmountDue()).isEqualTo(500000L);
        assertThat(response.getCompletedThisMonth()).isEqualTo(3);
    }

    @Test
    @DisplayName("납부 예정 목록 조회 성공")
    void getScheduleSuccess() {
        // given
        Long userId = 1L;
        PaymentSchedule schedule = PaymentSchedule.builder()
                .id(1L)
                .badge("default")
                .badgeLabel("예정")
                .taxName("부가가치세")
                .taxPeriod("2026년 1기")
                .deadline(LocalDate.now().plusDays(10))
                .amount(200000L)
                .isPaid(false)
                .build();

        given(paymentScheduleRepository.findByUser_IdAndIsPaidFalseOrderByDeadlineAsc(userId))
                .willReturn(List.of(schedule));

        // when
        List<PaymentScheduleItem> response = paymentService.getSchedule(userId);

        // then
        assertThat(response).hasSize(1);
        assertThat(response.get(0).getName()).isEqualTo("부가가치세");
        assertThat(response.get(0).getAmount()).isEqualTo(200000L);
    }

    @Test
    @DisplayName("납부 이력 조회 성공")
    void getHistorySuccess() {
        // given
        Long userId = 1L;
        PaymentHistory history = PaymentHistory.builder()
                .id(1L)
                .actedAt(LocalDate.now())
                .paymentType("납부")
                .badgeLabel("납부")
                .taxName("종합소득세")
                .amount(300000L)
                .status("납부완료")
                .build();
        Page<PaymentHistory> page = new PageImpl<>(List.of(history), PageRequest.of(0, 10), 1);

        given(paymentHistoryRepository.findAllByUser_Id(eq(userId), any())).willReturn(page);

        // when
        PagedResponse<PaymentHistoryItem> response = paymentService.getHistory(userId, 0, 10, null);

        // then
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getName()).isEqualTo("종합소득세");
        assertThat(response.getContent().get(0).getStatus()).isEqualTo("납부완료");
    }

    @Test
    @DisplayName("즉시 납부 처리 성공")
    void paySuccess() {
        // given
        Long userId = 1L;
        User user = User.builder().id(userId).build();
        PaymentSchedule schedule = PaymentSchedule.builder()
                .id(1L)
                .user(user)
                .taxName("원천세")
                .amount(150000L)
                .isPaid(false)
                .build();
        PayRequest request = new PayRequest(1L, "신용카드");

        given(paymentScheduleRepository.findById(1L)).willReturn(Optional.of(schedule));
        given(paymentHistoryRepository.count()).willReturn(10L);

        // when
        PayResponse response = paymentService.pay(userId, request);

        // then
        assertThat(response.getAmount()).isEqualTo(150000L);
        assertThat(response.getPaymentId()).startsWith("PAY-");
        assertThat(schedule.isPaid()).isTrue();
        verify(paymentScheduleRepository).save(schedule);
        verify(paymentHistoryRepository).save(any());
    }

    @Test
    @DisplayName("즉시 납부 처리 실패 - 이미 납부된 항목")
    void payFailAlreadyPaid() {
        // given
        Long userId = 1L;
        User user = User.builder().id(userId).build();
        PaymentSchedule schedule = PaymentSchedule.builder()
                .id(1L)
                .user(user)
                .isPaid(true)
                .build();
        PayRequest request = new PayRequest(1L, "계좌이체");

        given(paymentScheduleRepository.findById(1L)).willReturn(Optional.of(schedule));

        // when & then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> paymentService.pay(userId, request));
        assertThat(exception.getMessage()).isEqualTo("이미 납부된 항목입니다.");
    }

    @Test
    @DisplayName("즉시 납부 처리 실패 - 접근 권한 없음")
    void payFailForbidden() {
        // given
        Long userId = 1L;
        User user = User.builder().id(2L).build(); // Different user
        PaymentSchedule schedule = PaymentSchedule.builder()
                .id(1L)
                .user(user)
                .build();
        PayRequest request = new PayRequest(1L, "간편결제");

        given(paymentScheduleRepository.findById(1L)).willReturn(Optional.of(schedule));

        // when & then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> paymentService.pay(userId, request));
        assertThat(exception.getMessage()).isEqualTo("접근 권한이 없습니다.");
    }
}
