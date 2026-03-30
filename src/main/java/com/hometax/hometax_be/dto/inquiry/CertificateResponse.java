package com.hometax.hometax_be.dto.inquiry;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CertificateResponse {
    private String issuanceId;  // "ISS-YYYY-NNNNN" 형식
    private String issuedAt;    // ISO 8601: "YYYY-MM-DDTHH:mm:ss"
}