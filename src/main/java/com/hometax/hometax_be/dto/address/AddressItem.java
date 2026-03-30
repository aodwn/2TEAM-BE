package com.hometax.hometax_be.dto.address;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddressItem {
    private String roadAddress;    // 도로명 주소
    private String jibunAddress;   // 지번 주소
    private String zipCode;        // 우편번호
}
