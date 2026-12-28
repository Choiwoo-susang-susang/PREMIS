package com.premis.domain.contract.repository;

/*
 * 1222_백종민_결재로 올린 새 계약 조건을 저장하고 찾는 저장소 추가
 * 1223_백종민_결재함 목록에 보여 줄 결재 종류와 건물·호실·임차인 조회 추가
 * 1228_김주형_계약 상세에 보여 줄 변경 이력 조회 추가
 */

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.premis.domain.contract.entity.ContractChangeRequest;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.premis.domain.contract.dto.ContractChangeHistory;
import com.premis.domain.contract.dto.ContractChangeSummary;

public interface ContractChangeRequestRepository extends JpaRepository<ContractChangeRequest, Long> {

    // 결재 1건에 상신 내용 1건
    Optional<ContractChangeRequest> findByApprovalId(Long approvalId);

    // 결재 여러 건의 대상을 한 번에 찾는다
    @Query("""
            select new com.premis.domain.contract.dto.ContractChangeSummary(
                r.approvalId, r.changeType, u.building.name, u.unitNo, t.companyName)
            from ContractChangeRequest r
            join Contract c on c.id = r.contractId
            join Unit u on u.id = c.unitId
            join Tenant t on t.id = c.tenantId
            where r.approvalId in :approvalIds
            """)
    List<ContractChangeSummary> findSummaries(@Param("approvalIds") Collection<Long> approvalIds);

    // 최근에 올린 것부터. 승인 대기, 반려, 기각된 것도 함께 찾는다
    @Query("""
            select new com.premis.domain.contract.dto.ContractChangeHistory(
                a.id, r.changeType, a.status, r.newStart, r.newEnd, r.newRent,
                q.name, s.name, a.rejectReason, a.createdAt, a.decidedAt)
            from ContractChangeRequest r
            join Approval a on a.id = r.approvalId
            join UserAccount q on q.id = a.requesterId
            join UserAccount s on s.id = a.assigneeId
            where r.contractId = :contractId
            order by a.id desc
            """)
    List<ContractChangeHistory> findHistories(@Param("contractId") Long contractId);
}