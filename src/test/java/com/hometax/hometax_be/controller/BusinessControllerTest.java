package com.hometax.hometax_be.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.business.*;
import com.hometax.hometax_be.service.BusinessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class BusinessControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper = new ObjectMapper();
    private MockHttpSession session;

    @Mock
    private BusinessService businessService;

    @InjectMocks
    private BusinessController businessController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(businessController).build();
        session = new MockHttpSession();
        session.setAttribute("userId", "testUser");
    }

    @Test
    @DisplayName("사업장 요약 조회 API 성공")
    void getSummaryApiSuccess() throws Exception {
        // given
        BusinessSummaryResponse response = BusinessSummaryResponse.builder()
                .issuedThisMonth(5)
                .untransmittedCount(0)
                .salesThisMonth(1000000L)
                .build();
        given(businessService.getSummary("testUser")).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/v1/business/summary").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.issuedThisMonth").value(5))
                .andExpect(jsonPath("$.data.salesThisMonth").value(1000000));
    }

    @Test
    @DisplayName("발급 세금계산서 목록 조회 API 성공")
    void getIssuedInvoicesApiSuccess() throws Exception {
        // given
        IssuedInvoiceItem item = IssuedInvoiceItem.builder()
                .id(1L)
                .receiverName("테스트상사")
                .supplyAmount(500000L)
                .build();
        PagedResponse<IssuedInvoiceItem> response = PagedResponse.<IssuedInvoiceItem>builder()
                .content(List.of(item))
                .page(0)
                .size(10)
                .totalElements(1)
                .build();
        given(businessService.getIssuedInvoices(eq("testUser"), anyInt(), anyInt(), any(), any(), any())).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/v1/business/invoices/issued")
                        .param("page", "0")
                        .param("size", "10")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].receiverName").value("테스트상사"));
    }

    @Test
    @DisplayName("수신 세금계산서 목록 조회 API 성공")
    void getReceivedInvoicesApiSuccess() throws Exception {
        // given
        ReceivedInvoiceItem item = ReceivedInvoiceItem.builder()
                .id(1L)
                .supplierName("공급상사")
                .supplyAmount(300000L)
                .confirmed(false)
                .build();
        PagedResponse<ReceivedInvoiceItem> response = PagedResponse.<ReceivedInvoiceItem>builder()
                .content(List.of(item))
                .page(0)
                .size(10)
                .totalElements(1)
                .build();
        given(businessService.getReceivedInvoices(eq("testUser"), anyInt(), anyInt(), any(), any(), any())).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/v1/business/invoices/received").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].supplierName").value("공급상사"));
    }

    @Test
    @DisplayName("세금계산서 발급 API 성공")
    void createInvoiceApiSuccess() throws Exception {
        // given
        CreateInvoiceRequest request = new CreateInvoiceRequest("일반", "123-45-67890", "테스트상사", 500000L, 50000L, "테스트품목", "2026-03-30");
        CreateInvoiceResponse response = CreateInvoiceResponse.builder()
                .invoiceId("INV-2026-000001")
                .status("전송완료")
                .build();
        given(businessService.createInvoice(eq("testUser"), any(), any())).willReturn(response);

        MockMultipartFile requestPart = new MockMultipartFile("request", "", "application/json", objectMapper.writeValueAsBytes(request));

        // when & then
        mockMvc.perform(multipart("/api/v1/business/invoices")
                        .file(requestPart)
                        .session(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.invoiceId").value("INV-2026-000001"));
    }

    @Test
    @DisplayName("세금계산서 발급 API 실패 - 유효성 검사 오류")
    void createInvoiceApiFailBadRequest() throws Exception {
        // given
        given(businessService.createInvoice(eq("testUser"), any(), any())).willThrow(new RuntimeException("유효하지 않은 세금계산서 유형입니다."));

        CreateInvoiceRequest request = new CreateInvoiceRequest("잘못된유형", "123-45-67890", "테스트상사", 500000L, 50000L, "테스트품목", "2026-03-30");
        MockMultipartFile requestPart = new MockMultipartFile("request", "", "application/json", objectMapper.writeValueAsBytes(request));

        // when & then
        mockMvc.perform(multipart("/api/v1/business/invoices")
                        .file(requestPart)
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("유효하지 않은 세금계산서 유형입니다."));
    }

    @Test
    @DisplayName("수신 세금계산서 확인 API 성공")
    void confirmInvoiceApiSuccess() throws Exception {
        // given
        ConfirmInvoiceResponse response = ConfirmInvoiceResponse.builder()
                .id(1L)
                .confirmed(true)
                .build();
        given(businessService.confirmInvoice("testUser", 1L)).willReturn(response);

        // when & then
        mockMvc.perform(put("/api/v1/business/invoices/received/1/confirm").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.confirmed").value(true));
    }

    @Test
    @DisplayName("수신 세금계산서 확인 API 실패 - 찾을 수 없음")
    void confirmInvoiceApiFailNotFound() throws Exception {
        // given
        given(businessService.confirmInvoice("testUser", 999L)).willThrow(new RuntimeException("세금계산서를 찾을 수 없습니다."));

        // when & then
        mockMvc.perform(put("/api/v1/business/invoices/received/999/confirm").session(session))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("세금계산서를 찾을 수 없습니다."));
    }

    @Test
    @DisplayName("수신 세금계산서 확인 API 실패 - 권한 없음")
    void confirmInvoiceApiFailForbidden() throws Exception {
        // given
        given(businessService.confirmInvoice("testUser", 1L)).willThrow(new RuntimeException("접근 권한이 없습니다."));

        // when & then
        mockMvc.perform(put("/api/v1/business/invoices/received/1/confirm").session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("접근 권한이 없습니다."));
    }

    @Test
    @DisplayName("세금계산서 유형별 통계 API 성공")
    void getInvoiceTypeStatsApiSuccess() throws Exception {
        // given
        List<InvoiceTypeStat> response = List.of(
                new InvoiceTypeStat("일반과세", 10),
                new InvoiceTypeStat("영세율", 2),
                new InvoiceTypeStat("수정발급", 1),
                new InvoiceTypeStat("미전송", 0)
        );
        given(businessService.getInvoiceTypeStats("testUser")).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/v1/business/invoice-type-stats").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].type").value("일반과세"))
                .andExpect(jsonPath("$.data[0].count").value(10))
                .andExpect(jsonPath("$.data[3].type").value("미전송"))
                .andExpect(jsonPath("$.data[3].count").value(0));
    }

    @Test
    @DisplayName("세션 없을 때 401 반환")
    void apiFailWithoutSession() throws Exception {
        mockMvc.perform(get("/api/v1/business/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("세션이 만료되었습니다."));
    }

    @Test
    @DisplayName("첨부파일 목록 조회 성공")
    void getAttachmentsApiSuccess() throws Exception {
        // given
        InvoiceAttachmentResponse attachment = InvoiceAttachmentResponse.builder()
                .id(1L)
                .originalFileName("test.pdf")
                .build();
        given(businessService.getAttachments(eq("testUser"), eq(1L))).willReturn(List.of(attachment));

        // when & then
        mockMvc.perform(get("/api/v1/business/invoices/1/attachments").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].originalFileName").value("test.pdf"));
    }
}
