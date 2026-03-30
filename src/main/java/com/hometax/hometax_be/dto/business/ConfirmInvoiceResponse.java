package com.hometax.hometax_be.dto.business;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfirmInvoiceResponse {

    private Long id;
    private Boolean confirmed;      // 항상 true
    private String confirmedAt;     // ISO 8601: "YYYY-MM-DDTHH:mm:ss"
}
