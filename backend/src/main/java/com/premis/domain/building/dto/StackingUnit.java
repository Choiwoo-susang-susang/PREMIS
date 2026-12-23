package com.premis.domain.building.dto;

/*
 * 1222_김주형_스태킹 플랜의 호실 한 칸 생성
 */

import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.entity.UnitStatus;
import com.premis.domain.contract.dto.UnitLease;

import java.math.BigDecimal;
import java.time.LocalDate;

public record StackingUnit(
        Long id,
        String unitNo,
        BigDecimal area,
        UnitStatus leaseStatus,
        boolean expiring,
        LocalDate vacantSince,
        Long vacantDays
) {

    public static StackingUnit of(Unit unit, UnitLease lease) {
        return new StackingUnit(unit.getId(), unit.getUnitNo(), unit.getArea(),
                lease.leaseStatus(), lease.expiring(), lease.vacantSince(), lease.vacantDays());
    }
}
