package com.hometax.hometax_be.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hometax.hometax_be.domain.entity.*;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.business.StoredFileInfo;
import com.hometax.hometax_be.dto.payment.*;
import com.hometax.hometax_be.dto.payment.filing.*;
import com.hometax.hometax_be.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentScheduleRepository paymentScheduleRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final UserRepository userRepository;
    private final TaxFilingRepository taxFilingRepository;
    private final TaxFilingAttachmentRepository taxFilingAttachmentRepository;
    private final FileStorageService fileStorageService;
    private final ObjectMapper objectMapper;

    private static final Map<String, String> TAX_LABELS = Map.of(
            "VAT", "부가가치세 신고",
            "GLOBAL_INCOME", "종합소득세 신고",
            "CORPORATE", "법인세 신고",
            "WITHHOLDING", "원천세 신고",
            "CAPITAL_GAINS", "양도소득세 신고",
            "GIFT", "증여세 신고"
    );

    private static final Map<String, String> TAX_KEYWORDS = Map.of(
            "VAT", "부가가치세",
            "GLOBAL_INCOME", "종합소득세",
            "CORPORATE", "법인세",
            "WITHHOLDING", "원천세",
            "CAPITAL_GAINS", "양도소득세",
            "GIFT", "증여세"
    );

    @Transactional(readOnly = true)
    public List<TaxFilingTypeItem> getFilingTypes() {
        return TAX_LABELS.entrySet().stream()
                .map(entry -> TaxFilingTypeItem.builder()
                        .taxType(entry.getKey())
                        .label(entry.getValue())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getFilingForm(String taxType, String userLoginId) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        
        String keyword = TAX_KEYWORDS.get(taxType);
        if (keyword == null) {
            throw new RuntimeException("잘못된 세목 코드입니다.");
        }

        List<PaymentSchedule> schedules = paymentScheduleRepository.findByUser_IdAndIsPaidFalseAndTaxNameContainingOrderByDeadlineAsc(user.getId(), keyword);
        PaymentSchedule schedule = schedules.isEmpty() ? null : schedules.get(0);

        Map<String, Object> data = new HashMap<>();
        data.put("taxType", taxType);
        data.put("label", TAX_LABELS.get(taxType));
        data.put("deadline", schedule != null ? schedule.getDeadline().toString() : null);

        // Prefilled data based on taxType
        Map<String, Object> prefilled = null;
        if (schedule != null) {
            prefilled = new HashMap<>();
            switch (taxType) {
                case "VAT":
                    data.put("taxPeriod", "2026년 1기"); // Example
                    data.put("taxpayerType", "일반과세자");
                    prefilled.put("taxableAmount", 25052415); // Mocked details as per docs
                    prefilled.put("taxAmount", schedule.getAmount());
                    break;
                case "GLOBAL_INCOME":
                    data.put("taxYear", 2025);
                    prefilled.put("totalIncome", 42000000);
                    prefilled.put("businessIncome", 38000000);
                    prefilled.put("otherIncome", 4000000);
                    break;
                case "CORPORATE":
                    data.put("fiscalYear", "2025-01-01~2025-12-31");
                    prefilled.put("taxableIncome", 150000000);
                    prefilled.put("calculatedTax", 19500000);
                    break;
                case "WITHHOLDING":
                    data.put("taxYearMonth", "2026-03");
                    prefilled.put("paymentYearMonth", "2026-03");
                    prefilled.put("withholdingTax", schedule.getAmount());
                    break;
                default:
                    prefilled = null;
            }
        }
        data.put("prefilled", prefilled);

        // Specific fields for types without prefilled in docs
        if (taxType.equals("CAPITAL_GAINS")) {
            data.put("taxYear", 2025);
        } else if (taxType.equals("GIFT")) {
            data.put("taxYear", 2025);
        }

        return data;
    }

    @Transactional
    public TaxFilingSubmitResponse submitFiling(String userLoginId, TaxFilingSubmitRequest request, List<MultipartFile> attachments) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        String filingNo = "FIL-" + Year.now().getValue() + "-" + String.format("%05d", taxFilingRepository.count() + 1);
        
        String formDataJson;
        try {
            formDataJson = objectMapper.writeValueAsString(request.getFormData());
        } catch (JsonProcessingException e) {
            throw new RuntimeException("신고서 데이터 처리 중 오류가 발생했습니다.");
        }

        // Determine taxPeriod and taxAmount from formData
        String taxPeriod = null;
        Long taxAmount = null;
        Map<String, Object> formData = request.getFormData();
        if (formData.containsKey("taxPeriod")) taxPeriod = (String) formData.get("taxPeriod");
        else if (formData.containsKey("taxYear")) taxPeriod = String.valueOf(formData.get("taxYear"));
        else if (formData.containsKey("taxYearMonth")) taxPeriod = (String) formData.get("taxYearMonth");
        else if (formData.containsKey("fiscalYear")) taxPeriod = (String) formData.get("fiscalYear");

        if (formData.containsKey("taxAmount")) taxAmount = ((Number) formData.get("taxAmount")).longValue();
        else if (formData.containsKey("calculatedTax")) taxAmount = ((Number) formData.get("calculatedTax")).longValue();
        else if (formData.containsKey("withholdingTax")) taxAmount = ((Number) formData.get("withholdingTax")).longValue();
        else if (formData.containsKey("giftAmount")) taxAmount = ((Number) formData.get("giftAmount")).longValue();
        else if (formData.containsKey("capitalGainsTax")) taxAmount = ((Number) formData.get("capitalGainsTax")).longValue();
        else if (formData.containsKey("incomeTax")) taxAmount = ((Number) formData.get("incomeTax")).longValue();

        TaxFiling filing = TaxFiling.builder()
                .user(user)
                .filingNo(filingNo)
                .taxType(request.getTaxType())
                .taxPeriod(taxPeriod)
                .taxAmount(taxAmount)
                .formData(formDataJson)
                .status("신고완료")
                .filedAt(LocalDateTime.now())
                .build();

        taxFilingRepository.save(filing);

        // Save to PaymentHistory
        PaymentHistory history = PaymentHistory.builder()
                .user(user)
                .paymentNo(filingNo) // Use filingNo as paymentNo for integrated history
                .paymentType("신고")
                .badgeLabel("신고")
                .taxName(TAX_LABELS.get(request.getTaxType()))
                .amount(taxAmount)
                .status("신고완료")
                .actedAt(LocalDate.now())
                .build();
        paymentHistoryRepository.save(history);

        // Handle attachments
        List<TaxFilingAttachment> savedAttachments = new ArrayList<>();
        if (attachments != null && !attachments.isEmpty()) {
            for (MultipartFile file : attachments) {
                if (file.isEmpty()) continue;
                StoredFileInfo storedFile = fileStorageService.store(file);
                TaxFilingAttachment attachment = TaxFilingAttachment.builder()
                        .taxFiling(filing)
                        .originalFileName(storedFile.getOriginalFileName())
                        .storedFileName(storedFile.getStoredFileName())
                        .filePath(storedFile.getFilePath())
                        .fileSize(storedFile.getFileSize())
                        .contentType(storedFile.getContentType())
                        .build();
                savedAttachments.add(taxFilingAttachmentRepository.save(attachment));
            }
        }

        return TaxFilingSubmitResponse.builder()
                .filingId(filingNo)
                .taxType(filing.getTaxType())
                .label(TAX_LABELS.get(filing.getTaxType()))
                .filedAt(filing.getFiledAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .status(filing.getStatus())
                .attachmentCount(savedAttachments.size())
                .build();
    }

    @Transactional(readOnly = true)
    public List<TaxFilingAttachmentItem> getFilingAttachments(String filingId, String userLoginId) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        
        TaxFiling filing = taxFilingRepository.findByFilingNo(filingId)
                .orElseThrow(() -> new RuntimeException("신고 내역을 찾을 수 없습니다."));

        if (!filing.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("접근 권한이 없습니다.");
        }

        List<TaxFilingAttachment> attachments = taxFilingAttachmentRepository.findAllByTaxFiling_Id(filing.getId());
        return attachments.stream()
                .map(a -> TaxFilingAttachmentItem.builder()
                        .id(a.getId())
                        .originalFileName(a.getOriginalFileName())
                        .fileSize(a.getFileSize())
                        .contentType(a.getContentType())
                        .createdAt(a.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                        .build())
                .collect(Collectors.toList());
    }

    public Resource downloadAttachment(String filingId, Long attachmentId, String userLoginId) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));

        TaxFiling filing = taxFilingRepository.findByFilingNo(filingId)
                .orElseThrow(() -> new RuntimeException("신고 내역을 찾을 수 없습니다."));

        if (!filing.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("접근 권한이 없습니다.");
        }

        TaxFilingAttachment attachment = taxFilingAttachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new RuntimeException("첨부파일을 찾을 수 없습니다."));

        if (!attachment.getTaxFiling().getId().equals(filing.getId())) {
            throw new RuntimeException("잘못된 요청입니다.");
        }

        return fileStorageService.loadAsResource(attachment.getFilePath());
    }

    public TaxFilingAttachment getAttachment(Long attachmentId) {
        return taxFilingAttachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new RuntimeException("첨부파일을 찾을 수 없습니다."));
    }

    @Transactional(readOnly = true)
    public PagedResponse<PaymentHistoryItem> getHistoryByLoginId(String userLoginId, int page, int size, String type) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return getHistory(user.getId(), page, size, type);
    }

    @Transactional(readOnly = true)
    public List<PaymentScheduleItem> getScheduleByLoginId(String userLoginId) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return getSchedule(user.getId());
    }

    @Transactional(readOnly = true)
    public PaymentSummaryResponse getSummaryByLoginId(String userLoginId) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return getSummary(user.getId());
    }

    @Transactional
    public PayResponse payByLoginId(String userLoginId, PayRequest request) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return pay(user.getId(), request);
    }

    @Transactional(readOnly = true)
    public PagedResponse<PaymentHistoryItem> getHistory(Long userId, int page, int size, String type) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("actedAt").descending());
        Page<PaymentHistory> historyPage;

        if (type == null || type.isEmpty()) {
            historyPage = paymentHistoryRepository.findAllByUser_Id(userId, pageable);
        } else {
            historyPage = paymentHistoryRepository.findAllByUser_IdAndPaymentType(userId, type, pageable);
        }

        List<PaymentHistoryItem> items = historyPage.getContent().stream()
                .map(this::convertToHistoryItem)
                .collect(Collectors.toList());

        return PagedResponse.<PaymentHistoryItem>builder()
                .content(items)
                .page(historyPage.getNumber())
                .size(historyPage.getSize())
                .totalElements(historyPage.getTotalElements())
                .totalPages(historyPage.getTotalPages())
                .last(historyPage.isLast())
                .build();
    }

    @Transactional(readOnly = true)
    public List<PaymentScheduleItem> getSchedule(Long userId) {
        List<PaymentSchedule> schedules = paymentScheduleRepository.findByUser_IdAndIsPaidFalseOrderByDeadlineAsc(userId);
        return schedules.stream()
                .map(this::convertToScheduleItem)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PaymentSummaryResponse getSummary(Long userId) {
        LocalDate now = LocalDate.now();
        int upcomingDeadlineCount = paymentScheduleRepository.countUpcomingDeadlines(userId, now.plusDays(7));
        Long amountDue = paymentScheduleRepository.sumAmountDue(userId);
        
        LocalDate monthStart = now.with(TemporalAdjusters.firstDayOfMonth());
        LocalDate monthEnd = now.with(TemporalAdjusters.lastDayOfMonth());
        int completedThisMonth = paymentHistoryRepository.countCompletedThisMonth(userId, monthStart, monthEnd);

        return PaymentSummaryResponse.builder()
                .upcomingDeadlineCount(upcomingDeadlineCount)
                .amountDue(amountDue != null ? amountDue : 0L)
                .completedThisMonth(completedThisMonth)
                .build();
    }

    @Transactional
    public PayResponse pay(Long userId, PayRequest request) {
        PaymentSchedule schedule = paymentScheduleRepository.findById(request.getScheduleId())
                .orElseThrow(() -> new RuntimeException("납부 예정 항목을 찾을 수 없습니다."));

        if (!schedule.getUser().getId().equals(userId)) {
            throw new RuntimeException("접근 권한이 없습니다.");
        }

        if (schedule.isPaid()) {
            throw new RuntimeException("이미 납부된 항목입니다.");
        }

        schedule.setPaid(true);
        paymentScheduleRepository.save(schedule);

        long nextSequence = paymentHistoryRepository.count() + 1;
        String paymentNo = "PAY-" + Year.now().getValue() + "-" + String.format("%05d", nextSequence);

        PaymentHistory history = PaymentHistory.builder()
                .user(schedule.getUser())
                .paymentNo(paymentNo)
                .paymentType("납부")
                .badgeLabel("납부")
                .taxName(schedule.getTaxName())
                .amount(schedule.getAmount())
                .status("납부완료")
                .paymentMethod(request.getPaymentMethod())
                .paidAt(LocalDateTime.now())
                .actedAt(LocalDate.now())
                .build();

        paymentHistoryRepository.save(history);

        return PayResponse.builder()
                .paymentId(paymentNo)
                .paidAt(history.getPaidAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .amount(schedule.getAmount())
                .build();
    }

    private PaymentHistoryItem convertToHistoryItem(PaymentHistory history) {
        return PaymentHistoryItem.builder()
                .id(history.getId())
                .date(history.getActedAt().toString())
                .badge(history.getPaymentType().equals("납부") ? "new" : "default")
                .badgeLabel(history.getBadgeLabel())
                .name(history.getTaxName())
                .amount(history.getAmount())
                .status(history.getStatus())
                .build();
    }

    private PaymentScheduleItem convertToScheduleItem(PaymentSchedule schedule) {
        return PaymentScheduleItem.builder()
                .id(schedule.getId())
                .badge(schedule.getBadge())
                .badgeLabel(schedule.getBadgeLabel())
                .name(schedule.getTaxName())
                .period(schedule.getTaxPeriod())
                .deadline(schedule.getDeadline().toString())
                .amount(schedule.getAmount())
                .build();
    }
}
