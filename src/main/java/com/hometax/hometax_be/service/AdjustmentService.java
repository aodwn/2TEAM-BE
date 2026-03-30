package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.AdjustmentDeduction;
import com.hometax.hometax_be.domain.entity.AdjustmentProgress;
import com.hometax.hometax_be.domain.entity.IncentiveApplication;
import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.domain.enums.IncentiveType;
import com.hometax.hometax_be.domain.enums.StepStatus;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.adjustment.*;
import com.hometax.hometax_be.repository.AdjustmentDeductionRepository;
import com.hometax.hometax_be.repository.AdjustmentProgressRepository;
import com.hometax.hometax_be.repository.IncentiveApplicationRepository;
import com.hometax.hometax_be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdjustmentService {

    private final AdjustmentProgressRepository adjustmentProgressRepository;
    private final AdjustmentDeductionRepository adjustmentDeductionRepository;
    private final IncentiveApplicationRepository incentiveApplicationRepository;
    private final UserRepository userRepository;

    public AdjustmentSummaryResponse getSummaryByLoginId(String userLoginId) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return getSummary(user.getId());
    }

    public List<AdjustmentStepItem> getStepsByLoginId(String userLoginId) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return getSteps(user.getId());
    }

    @Transactional
    public CalculateResponse calculateByLoginId(String userLoginId, CalculateRequest request) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return calculate(user.getId(), request);
    }

    public List<DeductionItem> getDeductionsByLoginId(String userLoginId) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return getDeductions(user.getId());
    }

    public PagedResponse<IncentiveHistoryItem> getIncentivesByLoginId(String userLoginId, int page, int size) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return getIncentives(user.getId(), page, size);
    }

    @Transactional
    public ApplyIncentiveResponse applyIncentiveByLoginId(String userLoginId, ApplyIncentiveRequest request) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return applyIncentive(user.getId(), request);
    }

    @Transactional
    public SubmitAdjustmentResponse submitByLoginId(String userLoginId, SubmitAdjustmentRequest request) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return submit(user.getId(), request);
    }

    public AdjustmentSummaryResponse getSummary(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        int currentYear = Year.now().getValue();
        AdjustmentProgress progress = adjustmentProgressRepository.findByUserAndTaxYear(user, currentYear)
                .orElse(null);

        int incentivePendingCount = incentiveApplicationRepository.countByUserAndStatus(user, "심사중");

        if (progress == null) {
            return AdjustmentSummaryResponse.builder()
                    .currentStep(1)
                    .totalSteps(4)
                    .estimatedRefund(null)
                    .incentivePendingCount(incentivePendingCount)
                    .build();
        }

        return AdjustmentSummaryResponse.builder()
                .currentStep(progress.getCurrentStep())
                .totalSteps(progress.getTotalSteps())
                .estimatedRefund(progress.getEstimatedRefund())
                .incentivePendingCount(incentivePendingCount)
                .build();
    }

    public List<AdjustmentStepItem> getSteps(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        int currentYear = Year.now().getValue();
        AdjustmentProgress progress = adjustmentProgressRepository.findByUserAndTaxYear(user, currentYear)
                .orElse(null);

        int currentStep = (progress != null) ? progress.getCurrentStep() : 1;

        String[] stepLabels = {
                "간소화 자료 수집",
                "공제내역 확인",
                "예상세액 계산",
                "신고서 제출"
        };

        List<AdjustmentStepItem> steps = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            String label = stepLabels[i - 1];
            String status;
            String subLabel;

            if (i < currentStep) {
                status = StepStatus.COMPLETED.getValue();
                subLabel = StepStatus.COMPLETED.getLabel();
            } else if (i == currentStep) {
                status = StepStatus.ACTIVE.getValue();
                subLabel = StepStatus.ACTIVE.getLabel();
            } else {
                status = StepStatus.PENDING.getValue();
                subLabel = StepStatus.PENDING.getLabel();
            }

            steps.add(AdjustmentStepItem.builder()
                    .step(i)
                    .label(label)
                    .subLabel(subLabel)
                    .status(status)
                    .build());
        }

        return steps;
    }

    public List<DeductionItem> getDeductions(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        int currentYear = Year.now().getValue();
        AdjustmentProgress progress = adjustmentProgressRepository.findByUserAndTaxYear(user, currentYear)
                .orElse(null);

        if (progress == null) {
            return new ArrayList<>();
        }

        List<AdjustmentDeduction> deductions = adjustmentDeductionRepository.findAllByAdjustmentProgress(progress);
        return deductions.stream()
                .map(d -> DeductionItem.builder()
                        .category(d.getCategory())
                        .name(d.getName())
                        .amount(d.getAmount())
                        .deductionLimit(d.getDeductionLimit())
                        .build())
                .collect(Collectors.toList());
    }

    public PagedResponse<IncentiveHistoryItem> getIncentives(Long userId, int page, int size) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        Pageable pageable = PageRequest.of(page, size, Sort.by("appliedAt").descending());
        Page<IncentiveApplication> applicationPage = incentiveApplicationRepository.findAllByUser(user, pageable);

        List<IncentiveHistoryItem> content = applicationPage.getContent().stream()
                .map(a -> IncentiveHistoryItem.builder()
                        .id(a.getId())
                        .year(String.valueOf(a.getTaxYear()))
                        .badge(a.getIncentiveType() == IncentiveType.WORK ? "import" : "new")
                        .badgeLabel(a.getIncentiveType().getLabel())
                        .appliedAt(a.getAppliedAt().toString())
                        .amount("심사중".equals(a.getStatus()) ? null : a.getAmount())
                        .status(a.getStatus())
                        .build())
                .collect(Collectors.toList());

        return PagedResponse.<IncentiveHistoryItem>builder()
                .content(content)
                .page(applicationPage.getNumber())
                .size(applicationPage.getSize())
                .totalElements(applicationPage.getTotalElements())
                .totalPages(applicationPage.getTotalPages())
                .last(applicationPage.isLast())
                .build();
    }

    @Transactional
    public ApplyIncentiveResponse applyIncentive(Long userId, ApplyIncentiveRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        IncentiveType type;
        if ("근로".equals(request.getType())) {
            type = IncentiveType.WORK;
        } else if ("자녀".equals(request.getType())) {
            type = IncentiveType.CHILDREN;
        } else {
            throw new RuntimeException("유효하지 않은 장려금 종류입니다.");
        }

        if (incentiveApplicationRepository.existsByUserAndTaxYearAndIncentiveTypeAndStatusNot(
                user, request.getTaxYear(), type, "반려")) {
            throw new RuntimeException("이미 신청된 장려금입니다.");
        }

        String applicationId = "INC-" + request.getTaxYear() + "-" + String.format("%05d", (int)(Math.random() * 100000));

        IncentiveApplication application = IncentiveApplication.builder()
                .user(user)
                .applicationNo(applicationId)
                .incentiveType(type)
                .taxYear(request.getTaxYear())
                .bankCode(request.getBankCode())
                .accountNumber(request.getAccountNumber())
                .status("심사중")
                .appliedAt(LocalDate.now())
                .build();

        incentiveApplicationRepository.save(application);

        return ApplyIncentiveResponse.builder()
                .applicationId(applicationId)
                .appliedAt(application.getAppliedAt().toString())
                .status(application.getStatus())
                .build();
    }

    @Transactional
    public SubmitAdjustmentResponse submit(Long userId, SubmitAdjustmentRequest request) {
        if (request.getConfirmedDeductions() == null || !request.getConfirmedDeductions()) {
            throw new RuntimeException("공제내역 확인이 필요합니다.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        AdjustmentProgress progress = adjustmentProgressRepository.findByUserAndTaxYear(user, request.getTaxYear())
                .orElseThrow(() -> new RuntimeException("해당 귀속연도의 연말정산 데이터가 없습니다."));

        if (progress.getSubmissionNo() != null) {
            throw new RuntimeException("이미 제출된 신고서입니다.");
        }

        String submissionId = "ADJ-" + request.getTaxYear() + "-" + String.format("%05d", (int)(Math.random() * 100000));

        progress.setSubmissionNo(submissionId);
        progress.setSubmittedAt(LocalDateTime.now());
        progress.setCurrentStep(4);
        adjustmentProgressRepository.save(progress);

        return SubmitAdjustmentResponse.builder()
                .submissionId(submissionId)
                .submittedAt(progress.getSubmittedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }

    @Transactional
    public CalculateResponse calculate(Long userId, CalculateRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        AdjustmentProgress progress = adjustmentProgressRepository.findByUserAndTaxYear(user, request.getTaxYear())
                .orElseThrow(() -> new RuntimeException("해당 귀속연도의 연말정산 데이터가 없습니다."));

        Long totalDeduction = adjustmentDeductionRepository.sumAmountByAdjustmentProgress(progress);
        
        // Mock values for totalIncome and alreadyPaidTax
        Long totalIncome = 50000000L; // 50,000,000 KRW
        Long alreadyPaidTax = 3000000L; // 3,000,000 KRW
        
        Long taxBase = Math.max(0, totalIncome - totalDeduction);
        
        // Simple tax calculation (e.g., 15%)
        Long calculatedTax = (long) (taxBase * 0.15);
        
        Long estimatedRefund = alreadyPaidTax - calculatedTax;

        progress.setEstimatedRefund(estimatedRefund);
        if (progress.getCurrentStep() < 3) {
            progress.setCurrentStep(3);
        }
        adjustmentProgressRepository.save(progress);

        return CalculateResponse.builder()
                .taxYear(request.getTaxYear())
                .totalIncome(totalIncome)
                .totalDeduction(totalDeduction)
                .taxBase(taxBase)
                .calculatedTax(calculatedTax)
                .alreadyPaidTax(alreadyPaidTax)
                .estimatedRefund(estimatedRefund)
                .build();
    }
}
