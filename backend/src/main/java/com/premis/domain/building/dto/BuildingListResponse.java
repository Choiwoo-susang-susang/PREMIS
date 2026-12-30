package com.premis.domain.building.dto;

/*
 * 1217_김주형_건물 목록과 구별 요약 응답 생성
 */

import java.util.List;

// summary는 현재 페이지가 아니라 검색 조건에 맞는 전체 건물 기준이다
public record BuildingListResponse(
        List<BuildingResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        List<DistrictSummary> summary
) {
}
