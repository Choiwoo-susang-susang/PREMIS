package com.premis.domain.noi.service;

/*
 1216_김암_임대료, 관리비, 운영비로 NOI를 계산하고 면적을 기준으로 공실률과 점유율을 산출하는 서비스 구현
 */

import com.premis.domain.noi.entity.BuildingMonthKpi;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class NoiService {
    public BigDecimal calculateNoi(
            BigDecimal rentalIncome,
            BigDecimal managementFee,
            BigDecimal operatingExpense
    ) {
        return rentalIncome
                .add(managementFee)
                .subtract(operatingExpense);
    }

    private void validateArea(
            BigDecimal totalArea, BigDecimal occupiedArea
    ) {

        if (totalArea.compareTo(BigDecimal.ZERO) <= 0
                || occupiedArea.compareTo(BigDecimal.ZERO) < 0){
            throw new IllegalArgumentException(
                    "총면적은 0보다 크고 점유면적은 0 이상이어야 합니다."
            );
        }

        if (occupiedArea.compareTo(totalArea)>0){
            throw new IllegalArgumentException(
                    "점유면적은 총면적을 초과할 수 없습니다."
            );
        }
    }

    public BigDecimal calculateVacancyRate(
            BigDecimal totalArea,
            BigDecimal occupiedArea
    ){
        validateArea(totalArea, occupiedArea);

        return totalArea
                .subtract(occupiedArea)
                .multiply(BigDecimal.valueOf(100))
                .divide(totalArea, 2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateOccupancyRate(
            BigDecimal totalArea,
            BigDecimal occupiedArea
    ){
        validateArea(totalArea, occupiedArea);
        return occupiedArea
                .multiply(BigDecimal.valueOf(100))
                .divide(totalArea, 2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateNoiChange(
            BigDecimal currentNoi,
            BigDecimal previousNoi
    ) {
        return currentNoi.subtract(previousNoi);
    }

    public boolean isComparable(
            BuildingMonthKpi current,
            BuildingMonthKpi previous
    ) {
        return current != null && previous != null && Boolean.TRUE.equals(current.getExpenseRegistered()) && Boolean.TRUE.equals(previous.getExpenseRegistered());
    }
}
