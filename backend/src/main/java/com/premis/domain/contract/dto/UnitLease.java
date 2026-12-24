package com.premis.domain.contract.dto;

/*
 * 1222_김주형_호실 하나의 임대 상태·공실·만기 계산 결과 생성
 */

import com.premis.domain.building.entity.UnitStatus;

import java.time.LocalDate;

// 임대 중이면 vacantSince와 vacantDays가 null, 임대 중이 아니면 contractEndDate가 null이다
public record UnitLease(
        UnitStatus leaseStatus,
        LocalDate contractEndDate,
        boolean expiring,
        LocalDate vacantSince,
        Long vacantDays
) {
}
