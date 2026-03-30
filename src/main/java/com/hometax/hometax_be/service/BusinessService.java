package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.TaxInvoice;
import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.business.*;
import com.hometax.hometax_be.repository.TaxInvoiceRepository;
import com.hometax.hometax_be.repository.TaxInvoiceSpecification;
import com.hometax.hometax_be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BusinessService {

    private final TaxInvoiceRepository taxInvoiceRepository;
    private final UserRepository userRepository;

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
    public CreateInvoiceResponse createInvoice(String userLoginId, CreateInvoiceRequest request) {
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

        return CreateInvoiceResponse.builder()
                .invoiceId(invoiceId)
                .issuedAt(LocalDateTime.now().format(ISO_DATETIME_FORMATTER))
                .status("전송완료")
                .build();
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
