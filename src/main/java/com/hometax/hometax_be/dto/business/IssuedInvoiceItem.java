package com.hometax.hometax_be.dto.business;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IssuedInvoiceItem {

    private Long id;
    private String issuedAt;        // "YYYY-MM-DD" (invoice_date)
    private String badge;           // "default"(일반) | "new"(영세율) | "import"(수정)
    private String badgeLabel;      // "일반", "영세율", "수정"
    private String receiverName;    // counterpart_name
    private Long supplyAmount;      // 공급가액 (원)
    private Long taxAmount;         // 세액 (원)
    private String status;          // "전송완료"
}
