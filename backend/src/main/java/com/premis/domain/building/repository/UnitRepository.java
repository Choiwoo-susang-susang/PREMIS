package com.premis.domain.building.repository;

/*
 * 1217_김주형_호실 조회 생성
 */

import com.premis.domain.building.entity.Unit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface UnitRepository extends JpaRepository<Unit, Long> {

    List<Unit> findByBuildingIdOrderByFloorDescUnitNoAsc(Long buildingId);

    List<Unit> findByBuildingIdInAndActiveTrue(Collection<Long> buildingIds);

    boolean existsByBuildingIdAndUnitNo(Long buildingId, String unitNo);

    // 수정할 때 자기 자신은 빼고 중복을 확인한다
    boolean existsByBuildingIdAndUnitNoAndIdNot(Long buildingId, String unitNo, Long id);
}
