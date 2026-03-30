package com.hometax.hometax_be.dto.payment;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentScheduleItem {
    private Long id;
    private String badge;       // "new" | "import" | "default"
    private String badgeLabel;  // "환급예정", "기한임박", "예정"
    private String name;        // 세금 종류명 (tax_name)
    private String period;      // 과세 기간 (tax_period)
    private String deadline;    // "YYYY-MM-DD"
    private Long amount;        // nullable — badge="new"(환급예정)인 경우 null
}
