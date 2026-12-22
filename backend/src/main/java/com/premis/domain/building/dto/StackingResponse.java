package com.premis.domain.building.dto;

/*
 * 1222_김주형_스태킹 플랜 응답 생성
 */

import java.util.List;

// 사용 중인 호실만 담고 높은 층부터 보여준다. vacantCount에는 승인 대기 호실도 들어간다
public record StackingResponse(
        Long buildingId,
        String buildingName,
        int unitCount,
        int vacantCount,
        List<StackingFloor> floors
) {
}
