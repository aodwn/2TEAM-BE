package com.hometax.hometax_be.dto.inquiry;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InquirySummaryResponse {
    private int cashReceiptMonthlyCount;    // 이번 달 현금영수증 조회 건수
    private int taxInvoiceUnprocessedCount; // 미처리 전자세금계산서 건수
    private int taxCertificateIssuedCount;  // 세금 증명 발급 건수 (이번 달 또는 전체)
}