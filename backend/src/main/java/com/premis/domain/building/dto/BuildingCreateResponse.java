package com.premis.domain.building.dto;

/*
 * 1222_김주형_건물 등록 결과 응답 생성 (건물 번호, 만든 호실 수)
 */

public record BuildingCreateResponse(Long id, int unitCount) {
}
