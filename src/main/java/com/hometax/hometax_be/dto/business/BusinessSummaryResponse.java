package com.hometax.hometax_be.dto.business;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BusinessSummaryResponse {

    private int issuedThisMonth;        // 이번 달 발급 건수
    private int untransmittedCount;     // 미전송 건수
    private Long salesThisMonth;        // 이번 달 매출 합계 (원)
}
