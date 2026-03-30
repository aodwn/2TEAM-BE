package com.hometax.hometax_be.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.inquiry.*;
import com.hometax.hometax_be.service.InquiryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class InquiryControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper = new ObjectMapper();
    private MockHttpSession session;

    @Mock
    private InquiryService inquiryService;

    @InjectMocks
    private InquiryController inquiryController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(inquiryController).build();
        session = new MockHttpSession();
        session.setAttribute("userId", "testUser");
    }

    @Test
    @DisplayName("조회/발급 요약 API 성공")
    void getSummaryApiSuccess() throws Exception {
        // given
        InquirySummaryResponse response = InquirySummaryResponse.builder()
                .cashReceiptMonthlyCount(5)
                .taxInvoiceUnprocessedCount(3)
                .taxCertificateIssuedCount(2)
                .build();
        given(inquiryService.getSummary("testUser")).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/v1/inquiry/summary").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.cashReceiptMonthlyCount").value(5))
                .andExpect(jsonPath("$.data.taxInvoiceUnprocessedCount").value(3))
                .andExpect(jsonPath("$.data.taxCertificateIssuedCount").value(2));
    }

    @Test
    @DisplayName("조회/발급 이력 목록 API 성공")
    void getHistoryApiSuccess() throws Exception {
        // given
        InquiryHistoryItem item = InquiryHistoryItem.builder()
                .id(1L)
                .date("2025-01-01")
                .badge("new")
                .badgeLabel("발급")
                .title("사업자등록증명")
                .status("발급완료")
                .build();
        PagedResponse<InquiryHistoryItem> response = PagedResponse.<InquiryHistoryItem>builder()
                .content(List.of(item))
                .totalElements(1)
                .totalPages(1)
                .page(0)
                .size(10)
                .last(true)
                .build();
        given(inquiryService.getHistory(eq("testUser"), anyInt(), anyInt(), any())).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/v1/inquiry/history").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].title").value("사업자등록증명"));
    }

    @Test
    @DisplayName("세금 증명서 발급 신청 API 성공")
    void issueCertificateApiSuccess() throws Exception {
        // given
        IssueCertificateRequest request = new IssueCertificateRequest("사업자등록증명", "은행제출용", "국민은행");
        CertificateResponse response = CertificateResponse.builder()
                .issuanceId("ISS-2025-00001")
                .issuedAt("2025-01-01T10:00:00")
                .build();
        given(inquiryService.issueCertificate(eq("testUser"), any())).willReturn(response);

        // when & then
        mockMvc.perform(post("/api/v1/inquiry/certificate")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.issuanceId").value("ISS-2025-00001"));
    }

    @Test
    @DisplayName("세션 없을 때 401 반환")
    void apiFailWithoutSession() throws Exception {
        mockMvc.perform(get("/api/v1/inquiry/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("세션이 만료되었습니다."));
    }
}
