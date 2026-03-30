package com.hometax.hometax_be.dto.adjustment;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitAdjustmentResponse {
    private String submissionId;  // "ADJ-YYYY-NNNNN" 형식
    private String submittedAt;   // ISO 8601: "YYYY-MM-DDTHH:mm:ss"
}
