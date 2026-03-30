package com.hometax.hometax_be.dto.adjustment;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalculateResponse {
    private Integer taxYear;
    private Long totalIncome;       // 총 소득 (원)
    private Long totalDeduction;    // 총 공제액 (원)
    private Long taxBase;           // 과세표준 (원)
    private Long calculatedTax;     // 산출세액 (원)
    private Long alreadyPaidTax;    // 기납부세액 (원)
    private Long estimatedRefund;   // 예상 환급세액 (원)
}
