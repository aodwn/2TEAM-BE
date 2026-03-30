package com.hometax.hometax_be.dto.dashboard;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardSummaryResponse {
    private int upcomingDeadlineCount;  // 신고 기한 임박 건수
    private Long amountDue;             // 납부 예정 세액 합계 (원)
    private int unconfirmedNoticeCount; // 미확인 전자고지 건수
}
