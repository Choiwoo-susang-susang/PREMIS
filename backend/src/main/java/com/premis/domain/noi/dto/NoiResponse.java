package com.premis.domain.noi.dto;

/*
 1217_김암_건물별 월간 수입과 운영비, NOI, 공실률 및 전월 비교 정보를 전달하는 응답 DTO
 */

import com.premis.domain.noi.entity.BuildingMonthKpi;

import java.math.BigDecimal;
import java.time.LocalDate;

public record NoiResponse(
        Long buildingId, // 건물 ID
        LocalDate month, // 기준월 (매월 1일)
        BigDecimal rentIncome, // 임대료 수입
        BigDecimal mgmtIncome, // 관리비 수입
        BigDecimal otherIncome, // 기타 수입
        BigDecimal operatingExpense, // 운영비 (임대인 지급액 제외)
        BigDecimal noi, // 순영업소득 (수입 합계 - 운영비)
        BigDecimal leasePayment, // 임대인 지급액 (미등록이면 null)
        BigDecimal subleaseProfit, // 전대 손익 (NOI - 임대인 지급액, 운영비나 지급액이 미등록이면 null)
        BigDecimal vacancyRate, // 공실률 (%, 호실 수 기준)
        BigDecimal noiChange, // 전월 대비 NOI 증감액 (비교할 수 없으면 null)
        Boolean comparable, // 전월과 비교 가능 여부
        Boolean expenseRegistered, // 운영비 등록 여부
        BigDecimal fullOccupancyIncome, // 만실 수입 (활성 호실의 목표 임대료 합계)
        BigDecimal vacancyLoss, // 공실 손실 (빈 호실의 목표 임대료 합계)
        BigDecimal breakevenOccupancy, // 손익분기 입주율 (%, 계산할 수 없으면 null)
        Integer targetMissingUnits, // 목표 임대료 미입력 호실 수
        Boolean masterLeaseRegistered // 임대인 지급액 등록 여부
) {
    // 저장된 KPI와 따로 계산한 공실률을 합쳐 응답으로 만든다.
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
                kpi.getLeasePayment(),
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
