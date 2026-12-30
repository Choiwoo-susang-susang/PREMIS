package com.premis.domain.contract.repository;

/*
 * 1217_김주형_호실별 계약 기간 조회 생성
 * 1222_김주형_호실의 전체 계약 기간 조회 추가
 * 1222_김주형_임차인의 끝나지 않은 계약 확인 추가
 * 1223_백종민_같은 호실에 기간이 겹치는 조건이 있는지 확인하는 조회 추가
 * 1227_김주형_여러 계약의 조건을 한 번에 찾는 조회 추가
 * 1229_김주형_한 달의 청구 대상 계약 조건 조회 추가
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

    List<ContractTerm> findByContractIdInOrderByStartDateAsc(Collection<Long> contractIds);

    boolean existsByUnitIdInAndEndDateGreaterThanEqual(Collection<Long> unitIds, LocalDate date);

    @Query("""
            select count(t) > 0 from ContractTerm t
            where t.contractId in (select c.id from Contract c where c.tenantId = :tenantId)
            and t.endDate >= :date
            """)
    boolean existsOpenTenantContract(@Param("tenantId") Long tenantId, @Param("date") LocalDate date);

    // 시작일과 종료일도 기간에 들어간다. 하루만 겹쳐도 true
    @Query("""
            select count(t) > 0 from ContractTerm t
            where t.unitId = :unitId
            and t.startDate <= :end
            and t.endDate >= :start
            """)
    boolean existsOverlap(@Param("unitId") Long unitId, @Param("start") LocalDate start, @Param("end") LocalDate end);

    // 그 달과 하루라도 겹치는 승인된 계약의 조건. 이미 청구한 계약은 빼고, 취소한 청구는 청구하지 않은 것으로 본다
    @Query("""
            select t from ContractTerm t
            where t.startDate <= :monthEnd
            and t.endDate >= :monthStart
            and t.contractId in (select c.id from Contract c where c.approvalStatus = ApprovalStatus.APPROVED)
            and t.contractId not in (
                select i.contractId from Invoice i
                where i.billingMonth = :monthStart
                and i.status <> InvoiceStatus.CANCELLED
            )
            order by t.contractId, t.startDate
            """)
    List<ContractTerm> findBillable(@Param("monthStart") LocalDate monthStart, @Param("monthEnd") LocalDate monthEnd);
}
