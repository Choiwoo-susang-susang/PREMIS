package com.premis.domain.contract.repository;

/*
 * 1217_김주형_호실별 계약 기간 조회 생성
 * 1222_김주형_호실의 전체 계약 기간 조회 추가
 * 1222_김주형_임차인의 끝나지 않은 계약 확인 추가
 */

import com.premis.domain.contract.entity.ContractTerm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface ContractTermRepository extends JpaRepository<ContractTerm, Long> {

    List<ContractTerm> findByUnitIdIn(Collection<Long> unitIds);

    List<ContractTerm> findByContractIdOrderByStartDateAsc(Long contractId);

    boolean existsByUnitIdInAndEndDateGreaterThanEqual(Collection<Long> unitIds, LocalDate date);

    @Query("""
            select count(t) > 0 from ContractTerm t
            where t.contractId in (select c.id from Contract c where c.tenantId = :tenantId)
            and t.endDate >= :date
            """)
    boolean existsOpenTenantContract(@Param("tenantId") Long tenantId, @Param("date") LocalDate date);
}
