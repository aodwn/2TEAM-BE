package com.hometax.hometax_be.dto.payment;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentSummaryResponse {
    private int upcomingDeadlineCount;  // 신고 기한 임박 건수
    private Long amountDue;             // 납부 예정 세액 합계 (원)
    private int completedThisMonth;     // 이번 달 납부 완료 건수
}
