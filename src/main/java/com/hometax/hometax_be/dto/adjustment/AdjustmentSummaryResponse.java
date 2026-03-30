package com.hometax.hometax_be.dto.adjustment;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdjustmentSummaryResponse {
    private int currentStep;             // 연말정산 현재 단계 (1~4)
    private int totalSteps;              // 총 단계 수 (항상 4)
    
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long estimatedRefund;        // 예상 환급세액 (원)
    
    private int incentivePendingCount;   // 심사 중인 장려금 건수
}
