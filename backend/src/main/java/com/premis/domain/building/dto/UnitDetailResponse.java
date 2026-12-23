package com.premis.domain.building.dto;

/*
 * 1222_김주형_호실 상세 응답 생성
 */

import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.entity.UnitStatus;
import com.premis.domain.contract.dto.UnitContract;
import com.premis.domain.contract.dto.UnitLease;

import java.math.BigDecimal;
import java.time.LocalDate;

// 임대 중이 아니면 contract가 null이다. 미수(unpaidAmount)는 청구 기능이 생기기 전까지 null이다
public record UnitDetailResponse(
        Long id,
        Long buildingId,
        String buildingName,
        String unitNo,
        int floor,
        BigDecimal area,
        BigDecimal targetRent,
        boolean isActive,
        UnitStatus leaseStatus,
        boolean expiring,
        LocalDate vacantSince,
        Long vacantDays,
        UnitContract contract,
        BigDecimal unpaidAmount
) {

    public static UnitDetailResponse of(Unit unit, UnitLease lease, UnitContract contract) {
        return new UnitDetailResponse(unit.getId(), unit.getBuilding().getId(), unit.getBuilding().getName(),
                unit.getUnitNo(), unit.getFloor(), unit.getArea(), unit.getTargetRent(), unit.isActive(),
                lease.leaseStatus(), lease.expiring(), lease.vacantSince(), lease.vacantDays(), contract, null);
    }
}
