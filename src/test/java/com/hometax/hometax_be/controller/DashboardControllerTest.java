package com.hometax.hometax_be.controller;

import com.hometax.hometax_be.dto.dashboard.DashboardNoticeItem;
import com.hometax.hometax_be.dto.dashboard.DashboardSummaryResponse;
import com.hometax.hometax_be.service.DashboardService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DashboardControllerTest {

    private MockMvc mockMvc;

    @Mock
    private DashboardService dashboardService;

    @InjectMocks
    private DashboardController dashboardController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(dashboardController).build();
    }

    @Test
    @DisplayName("대시보드 요약 정보 조회 - 세션 없음 시 401")
    void getSummary_NoSession_Unauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("세션이 만료되었습니다."));
    }

    @Test
    @DisplayName("대시보드 요약 정보 조회 성공")
    void getSummary_Success() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", "testuser");

        DashboardSummaryResponse response = DashboardSummaryResponse.builder()
                .upcomingDeadlineCount(2)
                .amountDue(500000L)
                .unconfirmedNoticeCount(3)
                .build();

        given(dashboardService.getSummary("testuser")).willReturn(response);

        mockMvc.perform(get("/api/v1/dashboard/summary").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.upcomingDeadlineCount").value(2))
                .andExpect(jsonPath("$.data.amountDue").value(500000))
                .andExpect(jsonPath("$.data.unconfirmedNoticeCount").value(3));
    }

    @Test
    @DisplayName("공지사항 목록 조회 성공")
    void getNotices_Success() throws Exception {
        DashboardNoticeItem notice = DashboardNoticeItem.builder()
                .id(1L)
                .badge("new")
                .badgeLabel("신규")
                .title("공지사항 1")
                .date("2026-03-30")
                .build();

        given(dashboardService.getRecentNotices(5)).willReturn(Arrays.asList(notice));

        mockMvc.perform(get("/api/v1/dashboard/notices").param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].title").value("공지사항 1"));
    }
}
