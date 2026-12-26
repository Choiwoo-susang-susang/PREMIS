package com.premis.domain.noi.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

// 건물 한 곳의 월별 집계 결과를 KPI 저장·재집계에 넘기는 입력값이다.
public record MonthlyKpiInput(
        Long buildingId, // 건물 ID
        LocalDate month, // 기준월 (매월 1일)
        BigDecimal rentIncome, // 임대료 수입
        BigDecimal mgmtIncome, // 관리비 수입
        BigDecimal otherIncome, // 기타 수입
        BigDecimal operatingExpense, // 운영비 (임대인 지급액 제외)
        Integer totalUnits, // 전체 활성 호실 수
        Integer vacantUnits, // 월말 기준 공실 수
        Boolean expenseRegistered, // 운영비 등록 여부 (0원 등록과 미등록을 구분)
        BigDecimal leasePayment, // 임대인 지급액
        Boolean masterLeaseRegistered, // 임대인 지급액 등록 여부
        BigDecimal fullOccupancyIncome, // 만실 수입 (활성 호실의 목표 임대료 합계)
        BigDecimal vacancyLoss, // 공실 손실 (빈 호실의 목표 임대료 합계)
        Integer targetMissingUnits // 목표 임대료 미입력 호실 수
) {
}
