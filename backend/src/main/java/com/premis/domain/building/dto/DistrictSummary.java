package com.premis.domain.building.dto;

/*
 * 1217_김주형_구별 건물·호실·공실 합계 생성
 */

public record DistrictSummary(String district, int buildingCount, int unitCount, int vacantCount) {
}
