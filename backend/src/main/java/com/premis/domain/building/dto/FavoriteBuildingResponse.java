package com.premis.domain.building.dto;

/*
 * 1222_김주형_건물 즐겨찾기 저장 결과 응답 생성
 */

import java.util.List;

public record FavoriteBuildingResponse(List<Long> buildingIds) {
}
