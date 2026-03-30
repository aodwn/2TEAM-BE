package com.hometax.hometax_be.dto.notice;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NoticeListItem {
    private Long id;
    private String badge;       // "new" | "import" | "default"
    private String badgeLabel;  // "신규", "중요", "일반"
    private String title;
    private String date;        // "YYYY-MM-DD"
}
