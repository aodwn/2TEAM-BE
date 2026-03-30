package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.CertificateIssuance;
import com.hometax.hometax_be.domain.entity.InquiryHistory;
import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.inquiry.*;
import com.hometax.hometax_be.repository.CertificateIssuanceRepository;
import com.hometax.hometax_be.repository.InquiryHistoryRepository;
import com.hometax.hometax_be.repository.TaxInvoiceRepository;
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
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InquiryService {

    private final CertificateIssuanceRepository certificateIssuanceRepository;
    private final InquiryHistoryRepository inquiryHistoryRepository;
    private final TaxInvoiceRepository taxInvoiceRepository;
    private final UserRepository userRepository;

    @Transactional
    public CertificateResponse issueCertificate(String userLoginId, IssueCertificateRequest request) {
        User user = getUserByLoginId(userLoginId);
        long nextSequence = certificateIssuanceRepository.count() + 1;
        String issuanceNo = "ISS-" + Year.now() + "-" + String.format("%05d", nextSequence);
        LocalDateTime now = LocalDateTime.now();

        CertificateIssuance issuance = CertificateIssuance.builder()
                .userId(user.getId())
                .issuanceNo(issuanceNo)
                .certType(request.getType())
                .purpose(request.getPurpose())
                .submitTo(request.getSubmitTo())
                .issuedAt(now)
                .build();
        certificateIssuanceRepository.save(issuance);

        InquiryHistory history = InquiryHistory.builder()
                .userId(user.getId())
                .badge("new")
                .badgeLabel("발급")
                .title(request.getType())
                .status("발급완료")
                .actedAt(LocalDate.now())
                .build();
        inquiryHistoryRepository.save(history);

        return CertificateResponse.builder()
                .issuanceId(issuanceNo)
                .issuedAt(now.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }

    @Transactional(readOnly = true)
    public PagedResponse<InquiryHistoryItem> getHistory(String userLoginId, int page, int size, String type) {
        User user = getUserByLoginId(userLoginId);
        Pageable pageable = PageRequest.of(page, size, Sort.by("actedAt").descending());
        Page<InquiryHistory> historyPage;

        if (type == null || type.trim().isEmpty()) {
            historyPage = inquiryHistoryRepository.findAllByUserId(user.getId(), pageable);
        } else {
            historyPage = inquiryHistoryRepository.findAllByUserIdAndBadgeLabel(user.getId(), type, pageable);
        }

        List<InquiryHistoryItem> items = historyPage.getContent().stream()
                .map(history -> InquiryHistoryItem.builder()
                        .id(history.getId())
                        .date(history.getActedAt().toString())
                        .badge(history.getBadge())
                        .badgeLabel(history.getBadgeLabel())
                        .title(history.getTitle())
                        .status(history.getStatus())
                        .build())
                .collect(Collectors.toList());

        return PagedResponse.<InquiryHistoryItem>builder()
                .content(items)
                .totalElements(historyPage.getTotalElements())
                .totalPages(historyPage.getTotalPages())
                .page(historyPage.getNumber())
                .size(historyPage.getSize())
                .last(historyPage.isLast())
                .build();
    }

    @Transactional(readOnly = true)
    public InquirySummaryResponse getSummary(String userLoginId) {
        User user = getUserByLoginId(userLoginId);
        LocalDate now = LocalDate.now();
        LocalDate monthStart = now.withDayOfMonth(1);
        LocalDate monthEnd = now.withDayOfMonth(now.lengthOfMonth());

        int cashReceiptMonthlyCount = inquiryHistoryRepository.countByUserIdAndBadgeLabelAndActedAtBetween(
                user.getId(), "조회", monthStart, monthEnd);

        int taxInvoiceUnprocessedCount = taxInvoiceRepository.countUnconfirmedReceived(user.getId());

        int taxCertificateIssuedCount = certificateIssuanceRepository.countByUserId(user.getId());

        return InquirySummaryResponse.builder()
                .cashReceiptMonthlyCount(cashReceiptMonthlyCount)
                .taxInvoiceUnprocessedCount(taxInvoiceUnprocessedCount)
                .taxCertificateIssuedCount(taxCertificateIssuedCount)
                .build();
    }

    private User getUserByLoginId(String userLoginId) {
        return userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
    }
}