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
    // 건물과 월이 일치하는 KPI 한 건을 찾는다.
    Optional<BuildingMonthKpi> findByBuildingIdAndMonth(
            Long buildingId,
            LocalDate month
    );

    // 해당 월의 모든 건물 KPI를 조회한다.
    List<BuildingMonthKpi> findAllByMonth(LocalDate month);

    // 한 건물의 KPI를 시작월과 종료월을 포함해 월순으로 조회한다.
    List<BuildingMonthKpi> findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(Long buildingId, LocalDate startMonth, LocalDate endMonth);

    // 전체 건물의 KPI를 시작월과 종료월을 포함해 월순으로 조회한다.
    List<BuildingMonthKpi> findAllByMonthBetweenOrderByMonthAsc(LocalDate startMonth, LocalDate endMonth);

    // 해당 건물·월의 KPI가 이미 저장되어 있는지 확인한다.
    Boolean existsByBuildingIdAndMonth(Long buildingId, LocalDate month);

}
