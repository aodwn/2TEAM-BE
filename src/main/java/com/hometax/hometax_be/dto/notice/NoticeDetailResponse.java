package com.hometax.hometax_be.dto.notice;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NoticeDetailResponse {
    private Long id;
    private String badge;       // "new" | "import" | "default"
    private String badgeLabel;
    private String title;
    private String content;     // nullable (TEXT 컬럼)
    private String date;        // "YYYY-MM-DD"
}
