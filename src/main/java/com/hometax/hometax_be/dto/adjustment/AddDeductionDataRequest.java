package com.hometax.hometax_be.dto.adjustment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddDeductionDataRequest {
    @NotBlank(message = "카테고리는 필수입니다.")
    private String category;

    @NotBlank(message = "항목명은 필수입니다.")
    private String name;

    @NotNull(message = "금액은 필수입니다.")
    private Long amount;

    @NotNull(message = "귀속연도는 필수입니다.")
    private Integer taxYear;

    private String note;

    private MultipartFile file;
}
