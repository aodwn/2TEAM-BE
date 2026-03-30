package com.hometax.hometax_be.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.adjustment.*;
import com.hometax.hometax_be.service.AdjustmentService;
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
class AdjustmentControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper = new ObjectMapper();
    private MockHttpSession session;

    @Mock
    private AdjustmentService adjustmentService;

    @InjectMocks
    private AdjustmentController adjustmentController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(adjustmentController).build();
        session = new MockHttpSession();
        session.setAttribute("userId", "testUser");
    }

    @Test
    @DisplayName("요약 정보 조회 API 성공")
    void getSummaryApiSuccess() throws Exception {
        // given
        AdjustmentSummaryResponse response = AdjustmentSummaryResponse.builder()
                .currentStep(1)
                .totalSteps(4)
                .build();
        given(adjustmentService.getSummaryByLoginId("testUser")).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/v1/adjustment/summary").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.currentStep").value(1));
    }

    @Test
    @DisplayName("진행 단계 조회 API 성공")
    void getStepsApiSuccess() throws Exception {
        // given
        AdjustmentStepItem item = AdjustmentStepItem.builder()
                .step(1)
                .label("간소화 자료 수집")
                .status("active")
                .build();
        given(adjustmentService.getStepsByLoginId("testUser")).willReturn(List.of(item));

        // when & then
        mockMvc.perform(get("/api/v1/adjustment/steps").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].label").value("간소화 자료 수집"));
    }

    @Test
    @DisplayName("예상세액 계산 API 성공")
    void calculateApiSuccess() throws Exception {
        // given
        CalculateRequest request = new CalculateRequest(2025);
        CalculateResponse response = CalculateResponse.builder()
                .taxYear(2025)
                .estimatedRefund(100000L)
                .build();
        given(adjustmentService.calculateByLoginId(eq("testUser"), any())).willReturn(response);

        // when & then
        mockMvc.perform(post("/api/v1/adjustment/calculate")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.estimatedRefund").value(100000));
    }

    @Test
    @DisplayName("장려금 신청 API 성공")
    void applyIncentiveApiSuccess() throws Exception {
        // given
        ApplyIncentiveRequest request = new ApplyIncentiveRequest("근로", 2025, null, null);
        ApplyIncentiveResponse response = ApplyIncentiveResponse.builder()
                .applicationId("INC-2025-00001")
                .status("심사중")
                .build();
        given(adjustmentService.applyIncentiveByLoginId(eq("testUser"), any())).willReturn(response);

        // when & then
        mockMvc.perform(post("/api/v1/adjustment/incentives/apply")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.applicationId").value("INC-2025-00001"));
    }

    @Test
    @DisplayName("신고서 제출 API 성공")
    void submitApiSuccess() throws Exception {
        // given
        SubmitAdjustmentRequest request = new SubmitAdjustmentRequest(2025, true);
        SubmitAdjustmentResponse response = SubmitAdjustmentResponse.builder()
                .submissionId("ADJ-2025-00001")
                .build();
        given(adjustmentService.submitByLoginId(eq("testUser"), any())).willReturn(response);

        // when & then
        mockMvc.perform(post("/api/v1/adjustment/submit")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.submissionId").value("ADJ-2025-00001"));
    }

    @Test
    @DisplayName("세션 없을 때 401 반환")
    void apiFailWithoutSession() throws Exception {
        mockMvc.perform(get("/api/v1/adjustment/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("세션이 만료되었습니다."));
    }
}
