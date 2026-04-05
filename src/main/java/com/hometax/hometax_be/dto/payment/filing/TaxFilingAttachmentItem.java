package com.hometax.hometax_be.dto.payment.filing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxFilingAttachmentItem {
    private Long id;
    private String originalFileName;
    private Long fileSize;
    private String contentType;
    private String createdAt;
}
