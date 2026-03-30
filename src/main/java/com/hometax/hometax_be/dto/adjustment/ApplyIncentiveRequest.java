package com.hometax.hometax_be.dto.adjustment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApplyIncentiveRequest {
    @NotBlank(message = "장려금 종류를 선택해주세요.")
    private String type;            // "근로" | "자녀"

    @NotNull(message = "귀속연도를 입력해주세요.")
    private Integer taxYear;

    private String bankCode;        // nullable
    private String accountNumber;   // nullable
}
