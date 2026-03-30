package com.hometax.hometax_be.dto.adjustment;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubmitAdjustmentRequest {
    @NotNull(message = "귀속연도를 입력해주세요.")
    private Integer taxYear;

    @NotNull(message = "공제내역 확인 여부를 입력해주세요.")
    private Boolean confirmedDeductions;
}
