package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.Notice;
import com.hometax.hometax_be.dto.dashboard.DashboardNoticeItem;
import com.hometax.hometax_be.dto.dashboard.DashboardSummaryResponse;
import com.hometax.hometax_be.repository.NoticeRepository;
import com.hometax.hometax_be.repository.PaymentScheduleRepository;
import com.hometax.hometax_be.repository.TaxInvoiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private final NoticeRepository noticeRepository;
    private final PaymentScheduleRepository paymentScheduleRepository;
    private final TaxInvoiceRepository taxInvoiceRepository;
    private final com.hometax.hometax_be.repository.UserRepository userRepository;

    public List<DashboardNoticeItem> getRecentNotices(int limit) {
        if (limit <= 0) {
            limit = 1;
        }
        
        List<Notice> notices = noticeRepository.findAllByOrderByPublishedAtDesc(PageRequest.of(0, limit));
        
        return notices.stream()
                .map(this::toNoticeItem)
                .collect(Collectors.toList());
    }

    private DashboardNoticeItem toNoticeItem(Notice notice) {
        return DashboardNoticeItem.builder()
                .id(notice.getId())
                .badge(notice.getBadge())
                .badgeLabel(notice.getBadgeLabel())
                .title(notice.getTitle())
                .date(notice.getPublishedAt().toString())
                .build();
    }

    public DashboardSummaryResponse getSummary(String userLoginId) {
        com.hometax.hometax_be.domain.entity.User user = getUserByLoginId(userLoginId);
        Long userId = user.getId();
        
        int upcomingDeadlineCount = paymentScheduleRepository.countUpcomingDeadlines(userId, LocalDate.now().plusDays(7));
        Long amountDue = paymentScheduleRepository.sumAmountDue(userId);
        int unconfirmedNoticeCount = taxInvoiceRepository.countUnconfirmedReceived(userId);

        return DashboardSummaryResponse.builder()
                .upcomingDeadlineCount(upcomingDeadlineCount)
                .amountDue(amountDue != null ? amountDue : 0L)
                .unconfirmedNoticeCount(unconfirmedNoticeCount)
                .build();
    }

    private com.hometax.hometax_be.domain.entity.User getUserByLoginId(String userLoginId) {
        return userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
    }
}
