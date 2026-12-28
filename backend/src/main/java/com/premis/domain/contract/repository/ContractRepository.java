package com.premis.domain.contract.repository;

/*
 * 1222_김주형_승인 대기 계약이 있는 호실, 진행 중인 계약 조회 생성
 * 1222_김주형_임차인의 계약 목록 조회 추가
 * 1223_김주형_승인 대기 중인 신규 계약과의 기간 겹침 확인 추가
 * 1224_백종민_가상계좌번호에 쓸 다음 일련번호 조회 추가
 * 1227_김주형_계약 목록 검색 추가
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.contract.dto.ContractRow;
import com.premis.domain.contract.dto.TenantContract;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractChangeType;
import com.premis.domain.contract.entity.ContractRenewalStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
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

    boolean existsByTenantIdAndApprovalStatus(Long tenantId, ApprovalStatus approvalStatus);

    // 임차인의 승인·승인 대기 계약. 승인 대기 계약은 아직 기간이 없어서 left join으로 함께 가져온다
    @Query("""
            select new com.premis.domain.contract.dto.TenantContract(
                c.id, u.building.name, u.unitNo, min(t.startDate), max(t.endDate), c.approvalStatus)
            from Contract c
            join Unit u on u.id = c.unitId
            left join ContractTerm t on t.contractId = c.id
            where c.tenantId = :tenantId
            and c.approvalStatus in (ApprovalStatus.APPROVED, ApprovalStatus.PENDING)
            group by c.id, u.building.name, u.unitNo, c.approvalStatus
            order by c.id desc
            """)
    List<TenantContract> findTenantContracts(@Param("tenantId") Long tenantId);

    // 승인 대기 중인 신규 계약은 아직 계약 조건이 없어서 상신 내용의 기간으로 확인한다. 하루만 겹쳐도 true
    @Query("""
            select count(r) > 0 from ContractChangeRequest r
            where r.contractId in (select c.id from Contract c where c.unitId = :unitId)
            and r.approvalId in (select a.id from Approval a where a.status = ApprovalStatus.PENDING)
            and r.changeType = ContractChangeType.NEW
            and r.newStart <= :end
            and r.newEnd >= :start
            """)
    boolean existsPendingOverlap(@Param("unitId") Long unitId,
                                 @Param("start") LocalDate start, @Param("end") LocalDate end);

    // 부를때마다 1씩 커진다. 승인이 취소돼도 한번 나온 번호는 다시 나오지않는다.
    @Query(value = "select nextval('app.virtual_account_seq')", nativeQuery = true)
    long nextVirtualAccountSeq();

    // 계약 기간은 계약 조건(ContractTerm)에 있어서 exists로 확인한다. 기간은 frome ~ to 와 하루라도 겹치면 찾는다
    // 계약 상태는 DB에 없는 값이라 이름(글자)으로 비교한다
    // null인 날짜는 DB가 형식을 알 수 있도록 cast로 알려준다
    @Query("""
           select new com.premis.domain.contract.dto.ContractRow(
                c.id, u.building.name, u.unitNo, n.companyName,
                c.deposit, c.renewalStatus, c.approvalStatus, c.virtualAccountNo)
                from Contract c
            join Unit u on u.id = c.unitId
            join Tenant n on n.id = c.tenantId
            where c.approvalStatus in :approvalStatuses
            and (:buildingId is null or u.building.id = :buildingId)
            and (:tenantId is null or c.tenantId = :tenantId)
            and (:renewalStatus is null or c.renewalStatus = :renewalStatus)
            and (cast(:from as LocalDate) is null or exists (
                select 1 from ContractTerm t where t.contractId = c.id and t.endDate >= :from))
            and (cast(:to as LocalDate) is null or exists (
                select 1 from ContractTerm t where t.contractId = c.id and t.startDate <= :to))
            and (:status is null
                or (:status = 'BEFORE_START'
                    and exists (select 1 from ContractTerm t where t.contractId = c.id)
                    and not exists (select 1 from ContractTerm t where t.contractId = c.id and t.startDate <= :today))
                or (:status = 'ACTIVE'
                    and exists (select 1 from ContractTerm t where t.contractId = c.id and t.startDate <= :today)
                    and exists (select 1 from ContractTerm t where t.contractId = c.id and t.endDate >= :today))
                or (:status = 'ENDED'
                    and exists (select 1 from ContractTerm t where t.contractId = c.id)
                    and not exists (select 1 from ContractTerm t where t.contractId = c.id and t.endDate >= :today)))
            order by c.id desc
            """)
    Page<ContractRow> search(@Param("buildingId") Long buildingId,@Param("tenantId") Long tenantId,
                             @Param("status") String status,
                             @Param("renewalStatus") ContractRenewalStatus renewalStatus,
                             @Param("approvalStatuses") Collection<ApprovalStatus> approvalStatuses,
                             @Param("from") LocalDate from, @Param("to") LocalDate to,
                             @Param("today") LocalDate today, Pageable pageable);
}
