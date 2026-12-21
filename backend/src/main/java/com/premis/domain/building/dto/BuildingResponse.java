package com.premis.domain.building.dto;

/*
 * 1217_김주형_건물 목록 한 줄 응답 생성
 */

import com.premis.domain.building.entity.Building;

public record BuildingResponse(
    Long id,
    String name,
    String address,
    String district,
    boolean isActive,
    int unitCount,
    int vacantCount
) {

    public static BuildingResponse of(Building building, int unitCount, int vacantCount) {
        return new BuildingResponse(building.getId(), building.getName(), building.getAddress(),
                building.getDistrict(), building.isActive(), unitCount, vacantCount);
    }
}
