package com.hometax.hometax_be.dto.inquiry;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InquiryHistoryItem {
    private Long id;
    private String date;        // "YYYY-MM-DD" (acted_at)
    private String badge;       // "new" | "import" | "default"
    private String badgeLabel;  // "발급", "조회", "처리"
    private String title;       // 문서명
    private String status;      // "발급완료" | "조회완료" | "승인완료" | "처리중"
}