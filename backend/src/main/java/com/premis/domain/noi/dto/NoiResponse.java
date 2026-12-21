package com.premis.domain.noi.dto;

/*
 1217_김암_건물별 월간 수입과 운영비, NOI, 공실률 및 전월 비교 정보를 전달하는 응답 DTO
 */

import com.premis.domain.noi.entity.BuildingMonthKpi;

import java.math.BigDecimal;
import java.time.LocalDate;

public record NoiResponse(
        Long buildingId,
        LocalDate month,
        BigDecimal rentIncome,
        BigDecimal mgmtIncome,
        BigDecimal otherIncome,
        BigDecimal operatingExpense,
        BigDecimal noi,
        BigDecimal landlordPayment,
        BigDecimal subleaseProfit,
        BigDecimal vacancyRate,
        BigDecimal noiChange,
        Boolean comparable,
        Boolean expenseRegistered,
        BigDecimal fullOccupancyIncome,
        BigDecimal vacancyLoss,
        BigDecimal breakevenOccupancy,
        Integer targetMissingUnits,
        Boolean masterLeaseRegistered
) {
    public static NoiResponse from(
            BuildingMonthKpi kpi,
            BigDecimal vacancyRate
    ) {
        // Entity를 DTO로 변환
        return new NoiResponse(
                kpi.getBuildingId(),
                kpi.getMonth(),
                kpi.getRentIncome(),
                kpi.getMgmtIncome(),
                kpi.getOtherIncome(),
                kpi.getOperatingExpense(),
                kpi.getNoi(),
                kpi.getLandlordPayment(),
                kpi.getSubleaseProfit(),
                vacancyRate,
                kpi.getNoiChange(),
                kpi.getComparable(),
                kpi.getExpenseRegistered(),
                kpi.getFullOccupancyIncome(),
                kpi.getVacancyLoss(),
                kpi.getBreakevenOccupancy(),
                kpi.getTargetMissingUnits(),
                kpi.getMasterLeaseRegistered()
        );
    }
}
