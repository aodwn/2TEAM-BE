package com.hometax.hometax_be.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum IncentiveType {
    WORK("근로"),
    CHILDREN("자녀");

    private final String label;
}
