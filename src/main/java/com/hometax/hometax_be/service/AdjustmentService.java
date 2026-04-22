package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.*;
import com.hometax.hometax_be.domain.enums.IncentiveType;
import com.hometax.hometax_be.domain.enums.StepStatus;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.adjustment.*;
import com.hometax.hometax_be.repository.*;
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
    private final DeductionSubmissionRepository deductionSubmissionRepository;
    private final FileStorageService fileStorageService;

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

    public DeductionDataListResponse getDeductionDataByLoginId(String userLoginId, Integer taxYear) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return getDeductionData(user.getId(), taxYear);
    }

    @Transactional
    public DeductionDataItem addDeductionDataByLoginId(String userLoginId, AddDeductionDataRequest request) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return addDeductionData(user.getId(), request);
    }

    @Transactional
    public DeductionDataItem updateDeductionDataByLoginId(String userLoginId, Long id, UpdateDeductionDataRequest request) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return updateDeductionData(user.getId(), id, request);
    }

    @Transactional
    public void deleteDeductionDataByLoginId(String userLoginId, Long id) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        deleteDeductionData(user.getId(), id);
    }

    @Transactional
    public ConfirmDeductionDataResponse confirmDeductionDataByLoginId(String userLoginId, ConfirmDeductionDataRequest request) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return confirmDeductionData(user.getId(), request);
    }

    public DeductionDataListResponse getDeductionData(Long userId, Integer taxYear) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        AdjustmentProgress progress = adjustmentProgressRepository.findByUserAndTaxYear(user, taxYear)
                .orElse(null);

        List<DeductionSubmission> submissions = deductionSubmissionRepository.findAllByUserAndTaxYear(user, taxYear);
        Long totalAmount = submissions.stream().mapToLong(DeductionSubmission::getAmount).sum();

        List<DeductionDataItem> items = submissions.stream()
                .map(s -> DeductionDataItem.builder()
                        .id(s.getId())
                        .category(s.getCategory())
                        .name(s.getName())
                        .amount(s.getAmount())
                        .documentName(s.getDocumentName())
                        .documentUrl(s.getDocumentUrl())
                        .note(s.getNote())
                        .createdAt(s.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        boolean isConfirmed = false;
        LocalDateTime confirmedAt = null;
        if (!submissions.isEmpty()) {
            isConfirmed = submissions.get(0).getConfirmed();
            confirmedAt = submissions.get(0).getConfirmedAt();
        }

        return DeductionDataListResponse.builder()
                .taxYear(taxYear)
                .isConfirmed(isConfirmed)
                .confirmedAt(confirmedAt)
                .totalAmount(totalAmount)
                .items(items)
                .build();
    }

    @Transactional
    public DeductionDataItem addDeductionData(Long userId, AddDeductionDataRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        AdjustmentProgress progress = adjustmentProgressRepository.findByUserAndTaxYear(user, request.getTaxYear())
                .orElseGet(() -> {
                    AdjustmentProgress newProgress = AdjustmentProgress.builder()
                            .user(user)
                            .taxYear(request.getTaxYear())
                            .currentStep(1)
                            .totalSteps(4)
                            .build();
                    return adjustmentProgressRepository.save(newProgress);
                });

        if (progress.getCurrentStep() > 1) {
            throw new RuntimeException("이미 제출 확정된 연도입니다.");
        }

        String documentUrl = null;
        String documentName = null;

        if (request.getFile() != null && !request.getFile().isEmpty()) {
            com.hometax.hometax_be.dto.business.StoredFileInfo fileInfo = fileStorageService.store(request.getFile());
            documentUrl = "/api/v1/business/attachments/download?filePath=" + fileInfo.getFilePath(); // Reuse existing download endpoint pattern or logic
            documentName = fileInfo.getOriginalFileName();
        }

        DeductionSubmission submission = DeductionSubmission.builder()
                .user(user)
                .adjustmentProgress(progress)
                .taxYear(request.getTaxYear())
                .category(request.getCategory())
                .name(request.getName())
                .amount(request.getAmount())
                .documentUrl(documentUrl)
                .documentName(documentName)
                .note(request.getNote())
                .confirmed(false)
                .build();

        deductionSubmissionRepository.save(submission);

        return DeductionDataItem.builder()
                .id(submission.getId())
                .category(submission.getCategory())
                .name(submission.getName())
                .amount(submission.getAmount())
                .documentName(submission.getDocumentName())
                .documentUrl(submission.getDocumentUrl())
                .note(submission.getNote())
                .createdAt(LocalDateTime.now()) // Will be set by Auditing anyway
                .build();
    }

    @Transactional
    public DeductionDataItem updateDeductionData(Long userId, Long id, UpdateDeductionDataRequest request) {
        DeductionSubmission submission = deductionSubmissionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("항목을 찾을 수 없습니다."));

        if (!submission.getUser().getId().equals(userId)) {
            throw new RuntimeException("접근 권한이 없습니다.");
        }

        if (submission.getConfirmed()) {
            throw new RuntimeException("이미 제출 확정된 연도입니다.");
        }

        if (request.getName() != null) submission.setName(request.getName());
        if (request.getAmount() != null) submission.setAmount(request.getAmount());
        if (request.getNote() != null) submission.setNote(request.getNote());

        deductionSubmissionRepository.save(submission);

        return DeductionDataItem.builder()
                .id(submission.getId())
                .category(submission.getCategory())
                .name(submission.getName())
                .amount(submission.getAmount())
                .documentName(submission.getDocumentName())
                .documentUrl(submission.getDocumentUrl())
                .note(submission.getNote())
                .createdAt(submission.getCreatedAt())
                .build();
    }

    @Transactional
    public void deleteDeductionData(Long userId, Long id) {
        DeductionSubmission submission = deductionSubmissionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("항목을 찾을 수 없습니다."));

        if (!submission.getUser().getId().equals(userId)) {
            throw new RuntimeException("접근 권한이 없습니다.");
        }

        if (submission.getConfirmed()) {
            throw new RuntimeException("이미 제출 확정된 연도입니다.");
        }

        deductionSubmissionRepository.delete(submission);
    }

    @Transactional
    public ConfirmDeductionDataResponse confirmDeductionData(Long userId, ConfirmDeductionDataRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        List<DeductionSubmission> submissions = deductionSubmissionRepository.findAllByUserAndTaxYear(user, request.getTaxYear());
        if (submissions.isEmpty()) {
            throw new RuntimeException("제출할 항목이 없습니다.");
        }

        if (submissions.get(0).getConfirmed()) {
            throw new RuntimeException("이미 확정된 연도입니다.");
        }

        LocalDateTime now = LocalDateTime.now();
        for (DeductionSubmission s : submissions) {
            s.setConfirmed(true);
            s.setConfirmedAt(now);
        }
        deductionSubmissionRepository.saveAll(submissions);

        AdjustmentProgress progress = adjustmentProgressRepository.findByUserAndTaxYear(user, request.getTaxYear())
                .orElseThrow(() -> new RuntimeException("연말정산 데이터를 찾을 수 없습니다."));

        progress.setCurrentStep(2);
        adjustmentProgressRepository.save(progress);

        Long totalAmount = submissions.stream().mapToLong(DeductionSubmission::getAmount).sum();

        return ConfirmDeductionDataResponse.builder()
                .taxYear(request.getTaxYear())
                .totalSubmitted(submissions.size())
                .totalAmount(totalAmount)
                .confirmedAt(now)
                .build();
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
                .orElseGet(() -> adjustmentProgressRepository.save(
                        AdjustmentProgress.builder()
                                .user(user)
                                .taxYear(request.getTaxYear())
                                .currentStep(1)
                                .totalSteps(4)
                                .build()));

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
