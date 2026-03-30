package com.hometax.hometax_be.dto.business;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceTypeStat {

    private String type;    // "일반과세" | "영세율" | "수정발급" | "미전송"
    private int count;
}
