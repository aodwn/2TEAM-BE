package com.hometax.hometax_be.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum StepStatus {
    COMPLETED("completed", "완료"),
    ACTIVE("active", "진행 중"),
    PENDING("pending", "대기");

    private final String value;
    private final String label;
}
