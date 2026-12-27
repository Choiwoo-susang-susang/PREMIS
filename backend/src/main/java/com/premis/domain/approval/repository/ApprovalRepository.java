package com.premis.domain.approval.repository;


/*
 * 1221_백종민_결재함 목록 조회 (상태·종류·수신자·상신자 조건)
 * 1222_백종민_처리할 결재를 잠그고 찾기 추가
 * 1223_백종민_이미 대기 중인 결재가 있는지 확인하는 조회 추가
 * 1224_백종민_이미 다시 올린 결재인지 확인하는 조회 추가
 * 1224_김주형_마스터리스의 가장 최근 결재 조회 추가
 */


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;


import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface ApprovalRepository extends JpaRepository<Approval, Long> {

    // 값이 null인 조건은 건너뛴다.
    @Query("""
            select a from Approval a
            where (:status is null or a.status = :status)
              and (:type is null or a.type = :type)
              and (:assigneeId is null or a.assigneeId = :assigneeId)
              and (:requesterId is null or a.requesterId = :requesterId)
            """)
    Page<Approval> search(@Param("status") ApprovalStatus status,
                          @Param("type") ApprovalType type,
                          @Param("assigneeId") Long assigneeId,
                          @Param("requesterId") Long requesterId,
                          Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Approval a where a.id = :id")
    Optional<Approval> findByIdForUpdate(@Param("id") Long id);

    // 상신용. 같은 대상에 대기 중인 결재가 이미 있는지 확인
    boolean existsByContractIdAndStatus(Long contractId, ApprovalStatus status);

    boolean existsByMasterLeaseIdAndStatus(Long masterLeaseId, ApprovalStatus status);

    boolean existsByReportIdAndStatus(Long reportId, ApprovalStatus status);

    // 재상신용. 이 결재를 이전 결재로 가리키는 새 결재가 있는지 확인
    boolean existsByPrevApprovalId(Long prevApprovalId);

    // 마스터리스 상세에 보여 줄 가장 최근 결재
    Optional<Approval> findFirstByMasterLeaseIdOrderByIdDesc(Long masterLeaseId);
}
