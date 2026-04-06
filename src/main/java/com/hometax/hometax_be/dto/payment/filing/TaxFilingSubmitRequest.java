package com.hometax.hometax_be.dto.payment.filing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxFilingSubmitRequest {
    private String taxType;
    private Map<String, Object> formData;
}
