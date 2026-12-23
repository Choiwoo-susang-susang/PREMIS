package com.premis.domain.building.dto;

/*
 * 1222_김주형_건물 즐겨찾기 저장 요청 생성
 */

import jakarta.validation.constraints.NotNull;

import java.util.List;

// 보낸 목록으로 통째로 바꾼다. 빈 목록을 보내면 즐겨찾기를 모두 지운다
public record FavoriteBuildingRequest(
    @NotNull(message = "즐겨찾기할 건물 목록을 보내 주세요.")
    List<@NotNull(message = "건물 번호를 입력해 주세요.") Long> buildingIds
) {
}
