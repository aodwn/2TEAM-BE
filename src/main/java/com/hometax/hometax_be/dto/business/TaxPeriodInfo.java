package com.hometax.hometax_be.dto.business;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaxPeriodInfo {
    private String periodName;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDate deadline;
}
