package com.hometax.hometax_be.dto.adjustment;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfirmDeductionDataResponse {
    private Integer taxYear;
    private int totalSubmitted;
    private Long totalAmount;
    private LocalDateTime confirmedAt;
}
