package com.premis.domain.building.dto;
/*
 * 1230_김암_공실 호실 목록과 합계 응답 구현
 */

import java.math.BigDecimal;
import java.util.List;

public record VacantUnitListResponse(
        List<VacantUnitResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        BigDecimal totalMonthlyVacancyLoss,
        int targetMissingCount
) {
}
