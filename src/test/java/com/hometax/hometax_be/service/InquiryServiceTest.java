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
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class InquiryServiceTest {

    @Mock
    private CertificateIssuanceRepository certificateIssuanceRepository;
    @Mock
    private InquiryHistoryRepository inquiryHistoryRepository;
    @Mock
    private TaxInvoiceRepository taxInvoiceRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private InquiryService inquiryService;

    @Test
    @DisplayName("조회/발급 요약 정보 조회 성공")
    void getSummarySuccess() {
        // given
        User user = User.builder().id(1L).userLoginId("testUser").build();
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(user));
        given(inquiryHistoryRepository.countByUserIdAndBadgeLabelAndActedAtBetween(eq(1L), eq("조회"), any(), any()))
                .willReturn(5);
        given(taxInvoiceRepository.countUnconfirmedReceived(1L)).willReturn(3);
        given(certificateIssuanceRepository.countByUserId(1L)).willReturn(2);

        // when
        InquirySummaryResponse response = inquiryService.getSummary("testUser");

        // then
        assertThat(response.getCashReceiptMonthlyCount()).isEqualTo(5);
        assertThat(response.getTaxInvoiceUnprocessedCount()).isEqualTo(3);
        assertThat(response.getTaxCertificateIssuedCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("조회/발급 이력 목록 조회 성공")
    void getHistorySuccess() {
        // given
        User user = User.builder().id(1L).userLoginId("testUser").build();
        InquiryHistory history = InquiryHistory.builder()
                .id(1L)
                .userId(1L)
                .badge("new")
                .badgeLabel("발급")
                .title("사업자등록증명")
                .status("발급완료")
                .actedAt(LocalDate.now())
                .build();
        Page<InquiryHistory> page = new PageImpl<>(List.of(history), PageRequest.of(0, 10), 1);

        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(user));
        given(inquiryHistoryRepository.findAllByUserId(eq(1L), any())).willReturn(page);

        // when
        PagedResponse<InquiryHistoryItem> response = inquiryService.getHistory("testUser", 0, 10, null);

        // then
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getTitle()).isEqualTo("사업자등록증명");
        assertThat(response.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("세금 증명서 발급 신청 성공")
    void issueCertificateSuccess() {
        // given
        User user = User.builder().id(1L).userLoginId("testUser").build();
        IssueCertificateRequest request = new IssueCertificateRequest("사업자등록증명", "은행제출용", "국민은행");

        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(user));
        given(certificateIssuanceRepository.count()).willReturn(0L);

        // when
        CertificateResponse response = inquiryService.issueCertificate("testUser", request);

        // then
        assertThat(response.getIssuanceId()).startsWith("ISS-");
        assertThat(response.getIssuedAt()).isNotNull();
        verify(certificateIssuanceRepository).save(any(CertificateIssuance.class));
        verify(inquiryHistoryRepository).save(any(InquiryHistory.class));
    }
}
