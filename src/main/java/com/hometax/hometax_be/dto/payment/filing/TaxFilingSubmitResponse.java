package com.hometax.hometax_be.dto.payment.filing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxFilingSubmitResponse {
    private String filingId;
    private String taxType;
    private String label;
    private String filedAt;
    private String status;
    private int attachmentCount;
}
