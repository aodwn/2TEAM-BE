package com.hometax.hometax_be.dto.payment;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayResponse {
    private String paymentId;  // "PAY-YYYY-NNNNN" 형식
    private String paidAt;     // ISO 8601: "YYYY-MM-DDTHH:mm:ss"
    private Long amount;       // 납부 금액 (원)
}
