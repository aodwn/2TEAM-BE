package com.hometax.hometax_be.dto.adjustment;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfirmDeductionDataRequest {
    @NotNull(message = "귀속연도는 필수입니다.")
    private Integer taxYear;
}
