package com.premis.domain.contract.repository;

/*
 * 1222_김주형_승인 대기 계약이 있는 호실, 진행 중인 계약 조회 생성
 */

import com.premis.domain.contract.entity.Contract;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;

public interface ContractRepository extends JpaRepository<Contract, Long> {

    @Query("""
            select distinct c.unitId from Contract c
            where c.unitId in :unitIds
            and c.approvalStatus = ApprovalStatus.PENDING
            """)
    Set<Long> findPendingUnitIds(@Param("unitIds") Collection<Long> unitIds);

    // 기준일이 계약 기간 안에 있는 계약을 찾는다(시작일, 종료일 포함)
    @Query("""
            select c from Contract c
            where c.id in (
                select t.contractId from ContractTerm t
                where t.unitId = :unitId
                and t.startDate <= :date
                and t.endDate >= :date
            )
            """)
    Optional<Contract> findCurrentContract(@Param("unitId") Long unitId, @Param("date") LocalDate date);
}
