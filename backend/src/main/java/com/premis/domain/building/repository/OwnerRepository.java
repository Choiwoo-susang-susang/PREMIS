package com.premis.domain.building.repository;

/*
 * 1217_김주형_소유주 조회 생성
 */

import com.premis.domain.building.entity.Owner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OwnerRepository extends JpaRepository<Owner, Long> {

    // active가 null이면 전체조회
    @Query("""
            select o from Owner o
            where (:active is null or o.active = :active)
            order by o.name, o.id
            """)
    List<Owner> search(@Param("active") Boolean active);
}
