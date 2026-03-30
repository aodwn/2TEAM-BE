package com.hometax.hometax_be.dto.business;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateInvoiceResponse {

    private String invoiceId;   // "INV-YYYY-NNNNNN" 형식
    private String issuedAt;    // ISO 8601: "YYYY-MM-DDTHH:mm:ss" (생성 시각)
    private String status;      // "전송완료"
}
