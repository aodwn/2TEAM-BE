package com.hometax.hometax_be.dto.business;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateInvoiceRequest {

    @NotBlank(message = "세금계산서 유형을 선택해주세요.")
    private String type;                // "일반" | "영세율" | "수정"

    private String receiverBusinessNo;  // nullable — 사업자등록번호

    @NotBlank(message = "수신자 상호를 입력해주세요.")
    private String receiverName;

    @NotNull(message = "공급가액을 입력해주세요.")
    @Min(value = 0, message = "공급가액은 0 이상이어야 합니다.")
    private Long supplyAmount;

    @NotNull(message = "세액을 입력해주세요.")
    @Min(value = 0, message = "세액은 0 이상이어야 합니다.")
    private Long taxAmount;

    private String itemName;            // nullable — 품목명

    @NotBlank(message = "발급일을 입력해주세요.")
    private String issuedAt;            // "YYYY-MM-DD"
}
