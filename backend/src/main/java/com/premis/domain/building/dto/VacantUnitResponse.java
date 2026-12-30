package com.premis.domain.building.dto;
/*
 * 1230_김암_공실 호실 목록 한 줄 응답 구현
 */

import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.entity.UnitStatus;
import com.premis.domain.contract.dto.UnitLease;

import java.math.BigDecimal;
import java.time.LocalDate;

public record VacantUnitResponse(
        Long unitId,
        Long buildingId,
        String buildingName,
        String district,
        String unitNo,
        int floor,
        BigDecimal area,
        LocalDate vacantSince,
        Long vacantDays,
        BigDecimal targetRent,
        BigDecimal monthlyVacancyLoss,
        boolean pendingApproval
) {
    public static VacantUnitResponse of(Unit unit, UnitLease lease) {
        return new VacantUnitResponse(unit.getId(), unit.getBuilding().getId(), unit.getBuilding().getName(),
                unit.getBuilding().getDistrict(), unit.getUnitNo(), unit.getFloor(), unit.getArea(), lease.vacantSince(),
                lease.vacantDays(), unit.getTargetRent(), unit.getTargetRent(), lease.leaseStatus()== UnitStatus.PENDING_APPROVAL);
    }
}
