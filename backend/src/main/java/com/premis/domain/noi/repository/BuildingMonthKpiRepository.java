package com.premis.domain.noi.repository;

/*
 1216_김암_건물별 월간 KPI를 월·기간별로 조회하고 특정 건물의 해당 월 데이터 존재 여부를 확인하는 저장소 구현
 */

import com.premis.domain.noi.entity.BuildingMonthKpi;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BuildingMonthKpiRepository
    extends JpaRepository<BuildingMonthKpi, Long> {
    Optional<BuildingMonthKpi> findByBuildingIdAndMonth(
            Long buildingId,
            LocalDate month
    );

    List<BuildingMonthKpi> findAllByMonth(LocalDate month);

    List<BuildingMonthKpi> findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(Long buildingId, LocalDate startMonth, LocalDate endMonth);

    List<BuildingMonthKpi> findAllByMonthBetweenOrderByMonthAsc(LocalDate startMonth, LocalDate endMonth);

    Boolean existsByBuildingIdAndMonth(Long buildingId, LocalDate month);

}
