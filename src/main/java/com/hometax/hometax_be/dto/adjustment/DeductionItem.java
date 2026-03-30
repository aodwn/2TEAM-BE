package com.hometax.hometax_be.dto.adjustment;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeductionItem {
    private String category;        // "기본공제", "특별소득공제", "특별세액공제", "기타공제"
    private String name;            // 공제 항목명
    private Long amount;            // 공제 금액 (원)
    
    @JsonProperty("limit")
    private Long deductionLimit;    // 공제 한도 (원)
}
