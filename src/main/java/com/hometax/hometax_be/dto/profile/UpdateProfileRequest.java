package com.hometax.hometax_be.dto.profile;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProfileRequest {

    @NotBlank(message = "이름을 입력해주세요.")
    private String name;

    @Email(message = "이메일 형식이 올바르지 않습니다.")
    private String email;           // nullable

    @Pattern(regexp = "^\\d{3}-\\d{3,4}-\\d{4}$", message = "연락처 형식이 올바르지 않습니다.")
    private String phone;           // nullable

    private String address;         // nullable
    private String addressDetail;   // nullable
}
