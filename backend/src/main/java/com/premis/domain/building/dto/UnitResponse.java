package com.premis.domain.building.dto;

/*
 * 1217_김주형_호실 목록 한 줄 응답 생성
 * 1222_김주형_목표 임대료 추가
 */

import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.entity.UnitStatus;

import java.math.BigDecimal;

// 사용 중지한 호실은 공실로 세지 않으므로 status가 null이다
public record UnitResponse(
        Long id,
        String unitNo,
        int floor,
        BigDecimal area,
        BigDecimal targetRent,
        boolean isActive,
        UnitStatus status
) {

    public static UnitResponse of(Unit unit, UnitStatus status) {
        return new UnitResponse(unit.getId(), unit.getUnitNo(), unit.getFloor(), unit.getArea(),
                unit.getTargetRent(), unit.isActive(), status);
    }
}
