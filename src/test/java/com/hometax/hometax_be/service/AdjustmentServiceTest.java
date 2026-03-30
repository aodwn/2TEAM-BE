package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.AdjustmentProgress;
import com.hometax.hometax_be.domain.entity.IncentiveApplication;
import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.domain.enums.IncentiveType;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.adjustment.*;
import com.hometax.hometax_be.repository.AdjustmentDeductionRepository;
import com.hometax.hometax_be.repository.AdjustmentProgressRepository;
import com.hometax.hometax_be.repository.IncentiveApplicationRepository;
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
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdjustmentServiceTest {

    @Mock
    private AdjustmentProgressRepository adjustmentProgressRepository;
    @Mock
    private AdjustmentDeductionRepository adjustmentDeductionRepository;
    @Mock
    private IncentiveApplicationRepository incentiveApplicationRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AdjustmentService adjustmentService;

    @Test
    @DisplayName("요약 정보 조회 성공 - 데이터 있는 경우")
    void getSummarySuccessWithData() {
        // given
        User user = User.builder().id(1L).userLoginId("testUser").build();
        AdjustmentProgress progress = AdjustmentProgress.builder()
                .currentStep(2)
                .totalSteps(4)
                .estimatedRefund(100000L)
                .build();

        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(adjustmentProgressRepository.findByUserAndTaxYear(any(), anyInt())).willReturn(Optional.of(progress));
        given(incentiveApplicationRepository.countByUserAndStatus(any(), anyString())).willReturn(1);

        // when
        AdjustmentSummaryResponse response = adjustmentService.getSummary(1L);

        // then
        assertThat(response.getCurrentStep()).isEqualTo(2);
        assertThat(response.getEstimatedRefund()).isEqualTo(100000L);
        assertThat(response.getIncentivePendingCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("진행 단계 조회 성공")
    void getStepsSuccess() {
        // given
        User user = User.builder().id(1L).build();
        AdjustmentProgress progress = AdjustmentProgress.builder().currentStep(2).build();

        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(adjustmentProgressRepository.findByUserAndTaxYear(any(), anyInt())).willReturn(Optional.of(progress));

        // when
        List<AdjustmentStepItem> response = adjustmentService.getSteps(1L);

        // then
        assertThat(response).hasSize(4);
        assertThat(response.get(0).getStatus()).isEqualTo("completed");
        assertThat(response.get(1).getStatus()).isEqualTo("active");
        assertThat(response.get(2).getStatus()).isEqualTo("pending");
    }

    @Test
    @DisplayName("예상세액 계산 성공")
    void calculateSuccess() {
        // given
        User user = User.builder().id(1L).build();
        AdjustmentProgress progress = AdjustmentProgress.builder()
                .id(1L)
                .taxYear(2025)
                .currentStep(2)
                .build();
        CalculateRequest request = new CalculateRequest(2025);

        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(adjustmentProgressRepository.findByUserAndTaxYear(eq(user), eq(2025))).willReturn(Optional.of(progress));
        given(adjustmentDeductionRepository.sumAmountByAdjustmentProgress(any())).willReturn(10000000L);

        // when
        CalculateResponse response = adjustmentService.calculate(1L, request);

        // then
        assertThat(response.getTaxYear()).isEqualTo(2025);
        assertThat(response.getTotalDeduction()).isEqualTo(10000000L);
        assertThat(response.getEstimatedRefund()).isNotNull();
        assertThat(progress.getCurrentStep()).isEqualTo(3);
        verify(adjustmentProgressRepository).save(progress);
    }

    @Test
    @DisplayName("장려금 신청 성공")
    void applyIncentiveSuccess() {
        // given
        User user = User.builder().id(1L).build();
        ApplyIncentiveRequest request = new ApplyIncentiveRequest("근로", 2025, "001", "123456");

        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(incentiveApplicationRepository.existsByUserAndTaxYearAndIncentiveTypeAndStatusNot(any(), anyInt(), any(), anyString()))
                .willReturn(false);

        // when
        ApplyIncentiveResponse response = adjustmentService.applyIncentive(1L, request);

        // then
        assertThat(response.getApplicationId()).startsWith("INC-2025-");
        assertThat(response.getStatus()).isEqualTo("심사중");
        verify(incentiveApplicationRepository).save(any());
    }

    @Test
    @DisplayName("장려금 신청 실패 - 중복 신청")
    void applyIncentiveFailDuplicate() {
        // given
        User user = User.builder().id(1L).build();
        ApplyIncentiveRequest request = new ApplyIncentiveRequest("근로", 2025, "001", "123456");

        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(incentiveApplicationRepository.existsByUserAndTaxYearAndIncentiveTypeAndStatusNot(any(), anyInt(), any(), anyString()))
                .willReturn(true);

        // when & then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> adjustmentService.applyIncentive(1L, request));
        assertThat(exception.getMessage()).isEqualTo("이미 신청된 장려금입니다.");
    }

    @Test
    @DisplayName("신고서 제출 성공")
    void submitSuccess() {
        // given
        User user = User.builder().id(1L).build();
        AdjustmentProgress progress = AdjustmentProgress.builder()
                .taxYear(2025)
                .currentStep(3)
                .build();
        SubmitAdjustmentRequest request = new SubmitAdjustmentRequest(2025, true);

        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(adjustmentProgressRepository.findByUserAndTaxYear(user, 2025)).willReturn(Optional.of(progress));

        // when
        SubmitAdjustmentResponse response = adjustmentService.submit(1L, request);

        // then
        assertThat(response.getSubmissionId()).startsWith("ADJ-2025-");
        assertThat(progress.getCurrentStep()).isEqualTo(4);
        assertThat(progress.getSubmissionNo()).isNotNull();
        verify(adjustmentProgressRepository).save(progress);
    }

    @Test
    @DisplayName("장려금 내역 조회 성공")
    void getIncentivesSuccess() {
        // given
        User user = User.builder().id(1L).build();
        IncentiveApplication app = IncentiveApplication.builder()
                .id(1L)
                .taxYear(2025)
                .incentiveType(IncentiveType.WORK)
                .appliedAt(LocalDate.now())
                .status("심사중")
                .build();
        Page<IncentiveApplication> page = new PageImpl<>(List.of(app), PageRequest.of(0, 10), 1);

        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(incentiveApplicationRepository.findAllByUser(eq(user), any())).willReturn(page);

        // when
        PagedResponse<IncentiveHistoryItem> response = adjustmentService.getIncentives(1L, 0, 10);

        // then
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getBadgeLabel()).isEqualTo("근로");
        assertThat(response.getTotalElements()).isEqualTo(1);
    }
}
