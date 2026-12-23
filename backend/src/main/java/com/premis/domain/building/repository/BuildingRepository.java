package com.premis.domain.building.repository;

/*
 * 1217_김주형_건물 검색 생성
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
}
