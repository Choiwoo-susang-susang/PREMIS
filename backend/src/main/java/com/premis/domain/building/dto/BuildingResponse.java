package com.premis.domain.building.dto;

/*
 * 1217_김주형_건물 목록 한 줄 응답 생성
 * 1222_김주형_만기 예정 호실 수 추가
 */

import com.premis.domain.building.entity.Building;

public record BuildingResponse(
    Long id,
    String name,
    String address,
    String district,
    boolean isActive,
    int unitCount,
    int vacantCount,
    int expiringCount
) {

    public static BuildingResponse of(Building building, int unitCount, int vacantCount, int expiringCount) {
        return new BuildingResponse(building.getId(), building.getName(), building.getAddress(),
                building.getDistrict(), building.isActive(), unitCount, vacantCount, expiringCount);
    }
}
