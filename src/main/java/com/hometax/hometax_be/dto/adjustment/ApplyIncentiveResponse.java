package com.hometax.hometax_be.dto.adjustment;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplyIncentiveResponse {
    private String applicationId;   // "INC-YYYY-NNNNN" 형식
    private String appliedAt;       // "YYYY-MM-DD"
    private String status;          // 항상 "심사중"
}
