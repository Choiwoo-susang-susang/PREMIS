package com.premis.domain.approval.entity;



/*
 * 1221_백종민_결재 1건 (app.approval)
 * 1222_백종민_승인, 반려, 기각 처리 규칙 추가
 * 1224_백종민_반려된 결재를 재상신 규칙 추가
 */

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "approval", schema = "app")
public class Approval {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private ApprovalType type;

    // 대상은 셋 중 하나만 채운다 (ck_approval_target)
    @Column(name = "contract_id")
    private Long contractId;

    @Column(name = "report_id")
    private Long reportId;

    @Column(name = "master_lease_id")
    private Long masterLeaseId;

    @Column(name = "requester_id", nullable = false)
    private Long requesterId;

    @Column(name = "assignee_id", nullable = false)
    private Long assigneeId;

    @Column(name = "approver_id")
    private Long approverId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private ApprovalStatus status;

    @Column(name = "decided_at")
    private OffsetDateTime decidedAt;

    @Column(name = "reject_reason", columnDefinition = "TEXT")
    private String rejectReason;

    @Column(name = "prev_approval_id")
    private Long prevApprovalId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    // 새 결재를 대기 상태로 만든다. targetId는 종류에 맞는 대상 칸에 들어간다
    public static Approval submit(ApprovalType type, Long targetId, Long requesterId, Long assigneeId) {
        Approval approval = new Approval();
        approval.type = type;
        switch (type) {
            case CONTRACT_CHANGE -> approval.contractId = targetId;
            case MASTER_LEASE -> approval.masterLeaseId = targetId;
            case REPORT -> approval.reportId = targetId;
        }
        approval.requesterId = requesterId;
        approval.assigneeId = assigneeId;
        approval.status = ApprovalStatus.PENDING;
        approval.createdAt = OffsetDateTime.now();
        return approval;
    }

    // 대상과 올린 사람은 그대로두고, 어떤 결재를 고쳐 올렸는지 번호를 남김
    public static Approval resubmit(Approval rejected, Long assigneeId) {
        Approval approval = submit(rejected.type, rejected.getTargetId(), rejected.requesterId, assigneeId);
        approval.prevApprovalId = rejected.id;
        return approval;
    }

    public Long getTargetId(){
        return switch (type) {
            case CONTRACT_CHANGE -> contractId;
            case MASTER_LEASE -> masterLeaseId;
            case REPORT -> reportId;
        };
    }

    public void approve(Long actorId) {
        decide(ApprovalStatus.APPROVED, actorId, null);
    }
    public void reject(Long actorId, String reason) {
        decide(ApprovalStatus.REJECTED, actorId, reason);
    }

    public void dismiss(Long actorId, String reason) {
        decide(ApprovalStatus.DISMISSED, actorId, reason);
    }

    // 올린 사람인지 -> 기각된 결재인지 -> 반려된 결재인지 순서대로 막음
    public void checkResubmittable(Long actorId) {
        if(!requesterId.equals(actorId)){
            throw new BusinessException(ErrorCode.NOT_APPROVAL_REQUESTER);
        }
        if (status == ApprovalStatus.DISMISSED) {
            throw new BusinessException(ErrorCode.APPROVAL_DISMISSED);
        }
        if (status != ApprovalStatus.REJECTED) {
            throw new BusinessException(ErrorCode.APPROVAL_NOT_REJECTED);
        }
    }

    // 수신자인지 -> 아직 대기인지 -> 보고서가 기각인지 / 순서로 막음
    private void decide(ApprovalStatus next, Long actorId, String reason){
        if(!assigneeId.equals(actorId)) {
            throw new BusinessException(ErrorCode.NOT_APPROVAL_ASSIGNEE);
        }
        if (status != ApprovalStatus.PENDING) {
            throw new BusinessException(ErrorCode.APPROVAL_ALREADY_DECIDED);
        }
        if (next == ApprovalStatus.DISMISSED && type == ApprovalType.REPORT) {
            throw new BusinessException(ErrorCode.REPORT_DISMISS_NOT_ALLOWED);
        }
        OffsetDateTime now = OffsetDateTime.now();
        this.status = next;
        this.approverId = actorId;
        this.rejectReason = reason;
        this.decidedAt = now;
        this.updatedAt = now;
    }
}
