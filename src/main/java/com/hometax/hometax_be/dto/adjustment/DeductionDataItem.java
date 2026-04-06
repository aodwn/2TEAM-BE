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
public class DeductionDataItem {
    private Long id;
    private String category;
    private String name;
    private Long amount;
    private String documentName;
    private String documentUrl;
    private String note;
    private LocalDateTime createdAt;
}
