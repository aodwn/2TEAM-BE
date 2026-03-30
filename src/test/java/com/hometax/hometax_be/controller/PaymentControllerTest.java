package com.hometax.hometax_be.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.payment.*;
import com.hometax.hometax_be.service.PaymentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaymentController.class)
@AutoConfigureMockMvc(addFilters = false)
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaymentService paymentService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("요약 정보 조회 성공")
    void getSummarySuccess() throws Exception {
        // given
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", "testUser");

        PaymentSummaryResponse response = PaymentSummaryResponse.builder()
                .upcomingDeadlineCount(2)
                .amountDue(500000L)
                .completedThisMonth(3)
                .build();

        given(paymentService.getSummaryByLoginId("testUser")).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/v1/payment/summary").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.upcomingDeadlineCount").value(2))
                .andExpect(jsonPath("$.data.amountDue").value(500000));
    }

    @Test
    @DisplayName("납부 예정 목록 조회 성공")
    void getScheduleSuccess() throws Exception {
        // given
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", "testUser");

        PaymentScheduleItem item = PaymentScheduleItem.builder()
                .id(1L)
                .name("부가가치세")
                .amount(200000L)
                .build();

        given(paymentService.getScheduleByLoginId("testUser")).willReturn(List.of(item));

        // when & then
        mockMvc.perform(get("/api/v1/payment/schedule").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].name").value("부가가치세"));
    }

    @Test
    @DisplayName("납부 이력 조회 성공")
    void getHistorySuccess() throws Exception {
        // given
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", "testUser");

        PaymentHistoryItem item = PaymentHistoryItem.builder()
                .id(1L)
                .name("종합소득세")
                .status("납부완료")
                .build();
        PagedResponse<PaymentHistoryItem> response = PagedResponse.<PaymentHistoryItem>builder()
                .content(List.of(item))
                .totalElements(1)
                .build();

        given(paymentService.getHistoryByLoginId(eq("testUser"), anyInt(), anyInt(), any())).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/v1/payment/history").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].name").value("종합소득세"));
    }

    @Test
    @DisplayName("즉시 납부 처리 성공")
    void paySuccess() throws Exception {
        // given
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", "testUser");

        PayRequest request = new PayRequest(1L, "신용카드");
        PayResponse response = PayResponse.builder()
                .paymentId("PAY-2026-00001")
                .amount(150000L)
                .build();

        given(paymentService.payByLoginId(eq("testUser"), any())).willReturn(response);

        // when & then
        mockMvc.perform(post("/api/v1/payment/pay")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.paymentId").value("PAY-2026-00001"));
    }

    @Test
    @DisplayName("세션 만료 시 401 반환")
    void unauthorizedWhenNoSession() throws Exception {
        mockMvc.perform(get("/api/v1/payment/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("세션이 만료되었습니다."));
    }
}
