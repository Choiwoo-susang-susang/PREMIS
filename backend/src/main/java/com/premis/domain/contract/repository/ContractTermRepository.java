package com.premis.domain.contract.repository;

/*
 * 1217_김주형_호실별 계약 기간 조회 생성
 * 1222_김주형_호실의 전체 계약 기간 조회 추가
 */

import com.premis.domain.contract.entity.ContractTerm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface ContractTermRepository extends JpaRepository<ContractTerm, Long> {

    // 기준일이 계약 기간 안에 있는 호실 번호를 찾는다(시작일, 종료일 포함)
    @Query("""
            select distinct t.unitId from ContractTerm t
            where t.unitId in :unitIds
            and t.startDate <= :date
            and t.endDate >= :date
            """)
    Set<Long> findLeasedUnitIds(@Param("unitIds") Collection<Long> unitIds, @Param("date") LocalDate date);

    List<ContractTerm> findByUnitIdIn(Collection<Long> unitIds);

    List<ContractTerm> findByContractIdOrderByStartDateAsc(Long contractId);

    boolean existsByUnitIdInAndEndDateGreaterThanEqual(Collection<Long> unitIds, LocalDate date);
}
