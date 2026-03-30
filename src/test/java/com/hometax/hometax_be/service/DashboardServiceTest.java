package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.Notice;
import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.dto.dashboard.DashboardNoticeItem;
import com.hometax.hometax_be.dto.dashboard.DashboardSummaryResponse;
import com.hometax.hometax_be.repository.NoticeRepository;
import com.hometax.hometax_be.repository.PaymentScheduleRepository;
import com.hometax.hometax_be.repository.TaxInvoiceRepository;
import com.hometax.hometax_be.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private NoticeRepository noticeRepository;
    @Mock
    private PaymentScheduleRepository paymentScheduleRepository;
    @Mock
    private TaxInvoiceRepository taxInvoiceRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private DashboardService dashboardService;

    @Test
    @DisplayName("최신 공지사항 목록 조회 성공")
    void getRecentNotices_Success() {
        // given
        Notice notice1 = Notice.builder()
                .id(1L)
                .badge("new")
                .badgeLabel("신규")
                .title("공지사항 1")
                .publishedAt(LocalDate.now())
                .build();
        Notice notice2 = Notice.builder()
                .id(2L)
                .badge("default")
                .badgeLabel("일반")
                .title("공지사항 2")
                .publishedAt(LocalDate.now().minusDays(1))
                .build();

        given(noticeRepository.findAllByOrderByPublishedAtDesc(any(PageRequest.class)))
                .willReturn(Arrays.asList(notice1, notice2));

        // when
        List<DashboardNoticeItem> result = dashboardService.getRecentNotices(2);

        // then
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getTitle()).isEqualTo("공지사항 1");
        assertThat(result.get(1).getTitle()).isEqualTo("공지사항 2");
    }

    @Test
    @DisplayName("대시보드 요약 정보 조회 성공")
    void getSummary_Success() {
        // given
        String userLoginId = "testuser";
        User user = User.builder().id(1L).userLoginId(userLoginId).build();

        given(userRepository.findByUserLoginId(userLoginId)).willReturn(Optional.of(user));
        given(paymentScheduleRepository.countUpcomingDeadlines(eq(1L), any(LocalDate.class))).willReturn(2);
        given(paymentScheduleRepository.sumAmountDue(1L)).willReturn(500000L);
        given(taxInvoiceRepository.countUnconfirmedReceived(1L)).willReturn(3);

        // when
        DashboardSummaryResponse result = dashboardService.getSummary(userLoginId);

        // then
        assertThat(result.getUpcomingDeadlineCount()).isEqualTo(2);
        assertThat(result.getAmountDue()).isEqualTo(500000L);
        assertThat(result.getUnconfirmedNoticeCount()).isEqualTo(3);
    }
}
