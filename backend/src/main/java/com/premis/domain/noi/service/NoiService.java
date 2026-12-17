package com.premis.domain.noi.service;

/*
 1216_김암_임대료, 관리비, 운영비로 NOI를 계산하고 면적을 기준으로 공실률과 점유율을 산출하는 서비스 구현
 1217_김암_공실률은 호실 수 기준으로 변경하고 점유율은 면적 기준으로 유지
 */

import com.premis.domain.noi.dto.NoiResponse;
import com.premis.domain.noi.entity.BuildingMonthKpi;
import com.premis.domain.noi.repository.BuildingMonthKpiRepository;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class NoiService {

    private final BuildingMonthKpiRepository buildingMonthKpiRepository;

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

    public BigDecimal calculateVacancyRate(int totalUnits, int vacantUnits) {
        if (totalUnits <= 0) {
            throw new IllegalArgumentException("전체 호실 수는 0보다 커야 합니다.");
        }
        if (vacantUnits < 0 || vacantUnits > totalUnits) {
            throw new IllegalArgumentException("공실 수는 0 이상 전체 호실 수 이하여야 합니다.");
        }

        return BigDecimal.valueOf(vacantUnits)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(totalUnits), 2, RoundingMode.HALF_UP);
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
    // noi 계산
    public BigDecimal calculateNoiChange(
            BigDecimal currentNoi,
            BigDecimal previousNoi
    ) {
        return currentNoi.subtract(previousNoi);
    }

    //
    public boolean isComparable(
            BuildingMonthKpi current,
            BuildingMonthKpi previous
    ) {
        return current != null && previous != null && Boolean.TRUE.equals(current.getExpenseRegistered()) && Boolean.TRUE.equals(previous.getExpenseRegistered());
    }

    @Transactional(readOnly = true)
    public BuildingMonthKpi getBuildingMonthKpi(
            Long buildingId,
            LocalDate month
    ) {
        return buildingMonthKpiRepository
                .findByBuildingIdAndMonth(buildingId, month)
                .orElseThrow(()-> new IllegalArgumentException(
                "해당월의 KPI가 없습니다."
        ));
    }

    @Transactional(readOnly = true)
    public List<BuildingMonthKpi> getBuildingMonthKpis(
            Long buildingId,
            LocalDate startMonth,
            LocalDate endMonth
    ) {
        if (startMonth.isAfter(endMonth)){
            throw new IllegalArgumentException("시작 월은 종료 월보다 늦을 수 없습니다.");
        }
        return buildingMonthKpiRepository
                .findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(buildingId, startMonth, endMonth);
    }

    @Transactional(readOnly = true)
    public Optional<BigDecimal> getNoiChange(
            Long buildingId,
            LocalDate month
    ) {
        // 당월 kpi 조회
        var currentMonthKpi = getBuildingMonthKpi(buildingId, month);

        // 전월 kpi 조회
        var previousMonthKpi = buildingMonthKpiRepository.findByBuildingIdAndMonth(
                buildingId,
                month.minusMonths(1)
        ).orElse(null);

        // 비교가능 여부 조회
        if (!isComparable(currentMonthKpi, previousMonthKpi)) {
            return Optional.empty();
        }

        return Optional.of(calculateNoiChange(currentMonthKpi.getNoi(), previousMonthKpi.getNoi()));
    }
    @Transactional(readOnly = true)
    public NoiResponse getNoiResponse(
            Long buildingId,
            LocalDate month
    ) {
        var kpi = getBuildingMonthKpi(buildingId, month);

        var vacancyRate = calculateVacancyRate(
                kpi.getTotalUnits(),
                kpi.getVacantUnits()
        );
        return NoiResponse.from(kpi, vacancyRate);
    }

}
