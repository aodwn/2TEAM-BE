package com.hometax.hometax_be.dto.inquiry;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class IssueCertificateRequest {
    @NotBlank(message = "증명서 종류를 선택해주세요.")
    private String type;        // "사업자등록증명" | "납세증명" | "소득금액증명"
    private String purpose;     // nullable — 사용 목적
    private String submitTo;    // nullable — 제출처
}