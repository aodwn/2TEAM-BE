package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.InvoiceAttachment;
import com.hometax.hometax_be.domain.entity.PaymentSchedule;
import com.hometax.hometax_be.domain.entity.TaxInvoice;
import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.business.*;
import com.hometax.hometax_be.repository.InvoiceAttachmentRepository;
import com.hometax.hometax_be.repository.PaymentScheduleRepository;
import com.hometax.hometax_be.repository.TaxInvoiceRepository;
import com.hometax.hometax_be.repository.TaxInvoiceSpecification;
import com.hometax.hometax_be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BusinessService {

    private final TaxInvoiceRepository taxInvoiceRepository;
    private final UserRepository userRepository;
    private final PaymentScheduleRepository paymentScheduleRepository;
    private final FileStorageService fileStorageService;
    private final InvoiceAttachmentRepository invoiceAttachmentRepository;

    public BusinessSummaryResponse getSummary(String userLoginId) {
        User user = getUserByLoginId(userLoginId);
        LocalDate now = LocalDate.now();
        LocalDate startOfMonth = now.withDayOfMonth(1);
        LocalDate endOfMonth = now.withDayOfMonth(now.lengthOfMonth());

        int issuedThisMonth = taxInvoiceRepository.countIssuedThisMonth(user, startOfMonth, endOfMonth);
        int untransmittedCount = taxInvoiceRepository.countUntransmitted(user);
        Long salesThisMonth = taxInvoiceRepository.sumSalesThisMonth(user, startOfMonth, endOfMonth);

        return BusinessSummaryResponse.builder()
                .issuedThisMonth(issuedThisMonth)
                .untransmittedCount(untransmittedCount)
                .salesThisMonth(salesThisMonth)
                .build();
    }

    public PagedResponse<IssuedInvoiceItem> getIssuedInvoices(String userLoginId, int page, int size, String type, String fromStr, String toStr) {
        User user = getUserByLoginId(userLoginId);
        LocalDate from = parseDate(fromStr);
        LocalDate to = parseDate(toStr);

        Pageable pageable = PageRequest.of(page, size, Sort.by("invoiceDate").descending());
        Specification<TaxInvoice> spec = TaxInvoiceSpecification.forIssuedList(user, type, from, to);
        Page<TaxInvoice> invoicePage = taxInvoiceRepository.findAll(spec, pageable);

        List<IssuedInvoiceItem> content = invoicePage.getContent().stream()
                .map(this::mapToIssuedInvoiceItem)
                .collect(Collectors.toList());

        return PagedResponse.<IssuedInvoiceItem>builder()
                .content(content)
                .page(invoicePage.getNumber())
                .size(invoicePage.getSize())
                .totalElements(invoicePage.getTotalElements())
                .totalPages(invoicePage.getTotalPages())
                .last(invoicePage.isLast())
                .build();
    }

    public PagedResponse<ReceivedInvoiceItem> getReceivedInvoices(String userLoginId, int page, int size, Boolean confirmed, String fromStr, String toStr) {
        User user = getUserByLoginId(userLoginId);
        LocalDate from = parseDate(fromStr);
        LocalDate to = parseDate(toStr);

        Pageable pageable = PageRequest.of(page, size, Sort.by("invoiceDate").descending());
        Specification<TaxInvoice> spec = TaxInvoiceSpecification.forReceivedList(user, confirmed, from, to);
        Page<TaxInvoice> invoicePage = taxInvoiceRepository.findAll(spec, pageable);

        List<ReceivedInvoiceItem> content = invoicePage.getContent().stream()
                .map(this::mapToReceivedInvoiceItem)
                .collect(Collectors.toList());

        return PagedResponse.<ReceivedInvoiceItem>builder()
                .content(content)
                .page(invoicePage.getNumber())
                .size(invoicePage.getSize())
                .totalElements(invoicePage.getTotalElements())
                .totalPages(invoicePage.getTotalPages())
                .last(invoicePage.isLast())
                .build();
    }

    private static final DateTimeFormatter ISO_DATETIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Transactional
    public CreateInvoiceResponse createInvoice(String userLoginId, CreateInvoiceRequest request, MultipartFile[] attachments) {
        User user = getUserByLoginId(userLoginId);

        if (!isValidType(request.getType())) {
            throw new RuntimeException("유효하지 않은 세금계산서 유형입니다.");
        }

        LocalDate invoiceDate;
        try {
            invoiceDate = LocalDate.parse(request.getIssuedAt());
        } catch (Exception e) {
            throw new RuntimeException("발급일 형식이 올바르지 않습니다. (YYYY-MM-DD)");
        }

        List<StoredFileInfo> storedFiles = new ArrayList<>();
        try {
            // 1) 파일 저장
            if (attachments != null) {
                for (MultipartFile file : attachments) {
                    storedFiles.add(fileStorageService.store(file));
                }
            }

            // 2) TaxInvoice 저장
            String invoiceId = "INV-" + Year.now().getValue() + "-" + String.format("%06d", (int)(Math.random() * 1000000));
            TaxInvoice taxInvoice = TaxInvoice.builder()
                    .user(user)
                    .invoiceNo(invoiceId)
                    .direction("issued")
                    .invoiceType(request.getType())
                    .counterpartBusinessNo(request.getReceiverBusinessNo())
                    .counterpartName(request.getReceiverName())
                    .supplyAmount(request.getSupplyAmount())
                    .taxAmount(request.getTaxAmount())
                    .itemName(request.getItemName())
                    .transmitted(true)
                    .confirmed(false)
                    .invoiceDate(invoiceDate)
                    .build();
            taxInvoiceRepository.save(taxInvoice);

            // 3) InvoiceAttachment 엔티티 저장
            for (StoredFileInfo fileInfo : storedFiles) {
                InvoiceAttachment attachment = InvoiceAttachment.builder()
                        .taxInvoice(taxInvoice)
                        .originalFileName(fileInfo.getOriginalFileName())
                        .storedFileName(fileInfo.getStoredFileName())
                        .filePath(fileInfo.getFilePath())
                        .fileSize(fileInfo.getFileSize())
                        .contentType(fileInfo.getContentType())
                        .build();
                invoiceAttachmentRepository.save(attachment);
            }

            // 4) 추가: 해당 과세기간 매출 세액 집계 → payment_schedule 갱신
            updatePaymentScheduleForVat(user, taxInvoice.getInvoiceDate());

            return CreateInvoiceResponse.builder()
                    .invoiceId(invoiceId)
                    .issuedAt(LocalDateTime.now().format(ISO_DATETIME_FORMATTER))
                    .status("전송완료")
                    .build();

        } catch (RuntimeException e) {
            // 실패 시 저장된 파일 삭제 (Cleanup)
            for (StoredFileInfo fileInfo : storedFiles) {
                fileStorageService.delete(fileInfo.getFilePath());
            }
            throw e;
        } catch (Exception e) {
            for (StoredFileInfo fileInfo : storedFiles) {
                fileStorageService.delete(fileInfo.getFilePath());
            }
            throw new RuntimeException("세금계산서 발급 중 오류가 발생했습니다.", e);
        }
    }

    public List<InvoiceAttachmentResponse> getAttachments(String userLoginId, Long invoiceId) {
        User user = getUserByLoginId(userLoginId);
        TaxInvoice invoice = taxInvoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new RuntimeException("세금계산서를 찾을 수 없습니다."));

        // Ownership validation
        if (!invoice.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("접근 권한이 없습니다.");
        }

        return invoiceAttachmentRepository.findByTaxInvoiceId(invoiceId).stream()
                .map(this::mapToAttachmentResponse)
                .collect(Collectors.toList());
    }

    public Resource downloadAttachment(String userLoginId, Long invoiceId, Long attachmentId) {
        User user = getUserByLoginId(userLoginId);
        TaxInvoice invoice = taxInvoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new RuntimeException("세금계산서를 찾을 수 없습니다."));

        // Ownership validation
        if (!invoice.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("접근 권한이 없습니다.");
        }

        InvoiceAttachment attachment = invoiceAttachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new RuntimeException("첨부파일을 찾을 수 없습니다."));

        // Check if attachment belongs to the invoice
        if (!attachment.getTaxInvoice().getId().equals(invoiceId)) {
            throw new RuntimeException("유효하지 않은 요청입니다.");
        }

        return fileStorageService.loadAsResource(attachment.getFilePath());
    }

    public InvoiceAttachment getAttachmentEntity(Long attachmentId) {
        return invoiceAttachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new RuntimeException("첨부파일을 찾을 수 없습니다."));
    }

    private InvoiceAttachmentResponse mapToAttachmentResponse(InvoiceAttachment entity) {
        return InvoiceAttachmentResponse.builder()
                .id(entity.getId())
                .originalFileName(entity.getOriginalFileName())
                .fileSize(entity.getFileSize())
                .contentType(entity.getContentType())
                .createdAt(entity.getCreatedAt().format(ISO_DATETIME_FORMATTER))
                .build();
    }

    private void updatePaymentScheduleForVat(User user, LocalDate invoiceDate) {
        TaxPeriodInfo period = resolveTaxPeriod(invoiceDate);

        // 해당 기간 매출 세액 합산
        Long totalTaxAmount = taxInvoiceRepository.sumTaxAmountByUserAndDirectionAndPeriod(
            user, "issued", period.getStartDate(), period.getEndDate()
        );

        // payment_schedules에서 해당 기간 부가가치세 항목 조회
        Optional<PaymentSchedule> existing = paymentScheduleRepository
            .findByUserAndTaxNameAndTaxPeriod(user, "부가가치세", period.getPeriodName());

        if (existing.isPresent()) {
            // UPDATE: 세액 갱신
            PaymentSchedule schedule = existing.get();
            schedule.setAmount(totalTaxAmount);
        } else {
            // INSERT: 신규 생성
            PaymentSchedule schedule = PaymentSchedule.builder()
                .user(user)
                .badge("default")
                .badgeLabel("예정")
                .taxName("부가가치세")
                .taxPeriod(period.getPeriodName())
                .deadline(period.getDeadline())
                .amount(totalTaxAmount)
                .isPaid(false)
                .build();
            paymentScheduleRepository.save(schedule);
        }
    }

    private TaxPeriodInfo resolveTaxPeriod(LocalDate invoiceDate) {
        int year = invoiceDate.getYear();
        if (invoiceDate.getMonthValue() <= 6) {
            // 1기: 1/1 ~ 6/30, 신고기한 7/25
            return new TaxPeriodInfo(
                year + "년 1기",
                LocalDate.of(year, 1, 1),
                LocalDate.of(year, 6, 30),
                LocalDate.of(year, 7, 25)
            );
        } else {
            // 2기: 7/1 ~ 12/31, 신고기한 다음해 1/25
            return new TaxPeriodInfo(
                year + "년 2기",
                LocalDate.of(year, 7, 1),
                LocalDate.of(year, 12, 31),
                LocalDate.of(year + 1, 1, 25)
            );
        }
    }

    @Transactional
    public ConfirmInvoiceResponse confirmInvoice(String userLoginId, Long invoiceId) {
        User user = getUserByLoginId(userLoginId);
        TaxInvoice invoice = taxInvoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new RuntimeException("세금계산서를 찾을 수 없습니다."));

        if (!invoice.getDirection().equals("received")) {
            throw new RuntimeException("수신 세금계산서만 확인 처리할 수 있습니다.");
        }

        if (!invoice.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("접근 권한이 없습니다.");
        }

        if (!invoice.isConfirmed()) {
            invoice.setConfirmed(true);
            invoice.setConfirmedAt(LocalDateTime.now());
            taxInvoiceRepository.save(invoice);
        }

        return ConfirmInvoiceResponse.builder()
                .id(invoice.getId())
                .confirmed(true)
                .confirmedAt(invoice.getConfirmedAt().format(ISO_DATETIME_FORMATTER))
                .build();
    }

    public List<InvoiceTypeStat> getInvoiceTypeStats(String userLoginId) {
        User user = getUserByLoginId(userLoginId);
        List<TaxInvoiceRepository.InvoiceTypeCount> counts = taxInvoiceRepository.countByUserAndDirectionGroupByInvoiceType(user, "issued");
        int untransmittedCount = taxInvoiceRepository.countUntransmitted(user);

        Map<String, Integer> countMap = new HashMap<>();
        for (TaxInvoiceRepository.InvoiceTypeCount c : counts) {
            countMap.put(c.getInvoiceType(), c.getCount());
        }

        List<InvoiceTypeStat> stats = new ArrayList<>();
        stats.add(new InvoiceTypeStat("일반과세", countMap.getOrDefault("일반", 0)));
        stats.add(new InvoiceTypeStat("영세율", countMap.getOrDefault("영세율", 0)));
        stats.add(new InvoiceTypeStat("수정발급", countMap.getOrDefault("수정", 0)));
        stats.add(new InvoiceTypeStat("미전송", untransmittedCount));

        return stats;
    }

    private User getUserByLoginId(String userLoginId) {
        return userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
    }

    private LocalDate parseDate(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) return null;
        try {
            return LocalDate.parse(dateStr);
        } catch (Exception e) {
            throw new RuntimeException("날짜 형식이 올바르지 않습니다. (YYYY-MM-DD)");
        }
    }

    private boolean isValidType(String type) {
        return "일반".equals(type) || "영세율".equals(type) || "수정".equals(type);
    }

    private IssuedInvoiceItem mapToIssuedInvoiceItem(TaxInvoice entity) {
        return IssuedInvoiceItem.builder()
                .id(entity.getId())
                .issuedAt(entity.getInvoiceDate().toString())
                .badge(mapToBadge(entity.getInvoiceType()))
                .badgeLabel(entity.getInvoiceType())
                .receiverName(entity.getCounterpartName())
                .supplyAmount(entity.getSupplyAmount())
                .taxAmount(entity.getTaxAmount())
                .status(entity.isTransmitted() ? "전송완료" : "미전송")
                .build();
    }

    private ReceivedInvoiceItem mapToReceivedInvoiceItem(TaxInvoice entity) {
        return ReceivedInvoiceItem.builder()
                .id(entity.getId())
                .receivedAt(entity.getInvoiceDate().toString())
                .badge(mapToBadge(entity.getInvoiceType()))
                .badgeLabel(entity.getInvoiceType())
                .supplierName(entity.getCounterpartName())
                .supplyAmount(entity.getSupplyAmount())
                .taxAmount(entity.getTaxAmount())
                .confirmed(entity.isConfirmed())
                .build();
    }

    private String mapToBadge(String type) {
        switch (type) {
            case "일반": return "default";
            case "영세율": return "new";
            case "수정": return "import";
            default: return "default";
        }
    }
}
