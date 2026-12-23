package com.premis.domain.building.repository;

/*
 * 1217_김주형_건물 검색 생성
 * 1223_김암_월별 KPI 일괄 집계를 위한 활성 건물 ID 조회 추가
 */

import com.premis.domain.building.entity.Building;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BuildingRepository extends JpaRepository<Building, Long> {

    // 건물명이나 주소에 검색어가 들어간 건물을 찾는다. district, active가 null이면 그 조건은 빼고 찾는다
    @Query("""
            select b from Building b
            where (lower(b.name) like lower(concat('%', :keyword, '%'))
                    or lower(b.address) like lower(concat('%', :keyword, '%')))
                and (:district is null or b.district = :district)
                and (:active is null or b.active = :active)
            order by b.name, b.id
            """)
    List<Building> search(@Param("keyword") String keyword,
                          @Param("district") String district,
                          @Param("active") Boolean active);

    // 활성 건물의 ID 목록을 조회한다.
    @Query("select b.id from Building b where b.active = true order by b.name, b.id")
    List<Long> findAllActiveBuildingIds();
}
