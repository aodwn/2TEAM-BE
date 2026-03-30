package com.hometax.hometax_be.dto.payment;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentHistoryItem {
    private Long id;
    private String date;        // "YYYY-MM-DD" (acted_at)
    private String badge;       // "new" | "import" | "default"
    private String badgeLabel;  // "납부", "신고"
    private String name;        // 세금 종류명 (tax_name)
    private Long amount;        // nullable — status="신고완료"인 경우 null
    private String status;      // "납부완료" | "신고완료"
}
