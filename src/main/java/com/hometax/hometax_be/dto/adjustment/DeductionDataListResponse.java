package com.hometax.hometax_be.dto.adjustment;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeductionDataListResponse {
    private Integer taxYear;
    @JsonProperty("isConfirmed")
    private boolean isConfirmed;
    private LocalDateTime confirmedAt;
    private Long totalAmount;
    private List<DeductionDataItem> items;
}
