package com.premis.domain.building.repository;

/*
 * 1217_김주형_호실 조회 생성
 * 1223_김주형_계약 등록 중에 호실을 잠그는 조회 추가
 */

import com.premis.domain.building.entity.Unit;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UnitRepository extends JpaRepository<Unit, Long> {

    List<Unit> findByBuildingIdOrderByFloorDescUnitNoAsc(Long buildingId);

    List<Unit> findByBuildingIdInAndActiveTrue(Collection<Long> buildingIds);

    boolean existsByBuildingIdAndUnitNo(Long buildingId, String unitNo);

    // 수정할 때 자기 자신은 빼고 중복을 확인한다
    boolean existsByBuildingIdAndUnitNoAndIdNot(Long buildingId, String unitNo, Long id);

    // 같은 호실에 계약 두 건이 동시에 등록되지 않도록, 먼저 온 등록이 끝날 때까지 다음 등록을 기다리게 한다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Unit u where u.id = :unitId")
    Optional<Unit> findByIdForUpdate(@Param("unitId") Long unitId);
}
