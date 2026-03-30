package com.hometax.hometax_be.dto.adjustment;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncentiveHistoryItem {
    private Long id;
    private String year;            // 귀속연도 문자열 ("2025")
    private String badge;           // "import" (근로) | "new" (자녀)
    private String badgeLabel;      // "근로" | "자녀"
    private String appliedAt;       // "YYYY-MM-DD"
    private Long amount;            // nullable — status="심사중"인 경우 null
    private String status;          // "심사중" | "지급완료"
}
