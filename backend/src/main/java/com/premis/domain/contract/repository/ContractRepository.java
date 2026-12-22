package com.premis.domain.contract.repository;

/*
 * 1222_김주형_승인 대기 계약이 있는 호실 조회 생성
 */

import com.premis.domain.contract.entity.Contract;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Set;

public interface ContractRepository extends JpaRepository<Contract, Long> {

    @Query("""
            select distinct c.unitId from Contract c
            where c.unitId in :unitIds
            and c.approvalStatus = 'PENDING'
            """)
    Set<Long> findPendingUnitIds(@Param("unitIds") Collection<Long> unitIds);
}
