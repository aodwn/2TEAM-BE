package com.hometax.hometax_be.dto.adjustment;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdjustmentStepItem {
    private int step;           // 1, 2, 3, 4
    private String label;       // 단계 이름 (하드코딩)
    private String subLabel;    // 진행 상태 텍스트
    private String status;      // "completed" | "active" | "pending"
}
