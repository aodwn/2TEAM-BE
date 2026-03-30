package com.hometax.hometax_be.dto.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PayRequest {
    @NotNull(message = "납부 예정 ID를 입력해주세요.")
    private Long scheduleId;

    @NotBlank(message = "납부 수단을 선택해주세요.")
    private String paymentMethod; // "계좌이체" | "신용카드" | "간편결제"
}
