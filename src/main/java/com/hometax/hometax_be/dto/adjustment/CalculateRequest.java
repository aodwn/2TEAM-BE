package com.hometax.hometax_be.dto.adjustment;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CalculateRequest {
    @NotNull(message = "귀속연도를 입력해주세요.")
    private Integer taxYear;
}
