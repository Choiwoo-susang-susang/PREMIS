package com.premis.domain.noi.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MonthlyKpiInput(
        Long buildingId,
        LocalDate month,
        BigDecimal rentIncome,
        BigDecimal mgmtIncome,
        BigDecimal otherIncome,
        BigDecimal operatingExpense,
        Integer totalUnits,
        Integer vacantUnits,
        Boolean expenseRegistered,
        BigDecimal leasePayment,
        Boolean masterLeaseRegistered,
        BigDecimal fullOccupancyIncome,
        BigDecimal vacancyLoss,
        Integer targetMissingUnits
) {
}
