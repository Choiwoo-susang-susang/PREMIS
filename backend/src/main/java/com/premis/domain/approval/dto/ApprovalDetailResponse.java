package com.premis.domain.approval.dto;

/*
 * 1222_백종민_결재 상세와 처리 결과
 * 1223_백종민_결재 상세에 올린 종류, 대상 이름, 기존 조건과 새 조건 추가
 */

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalEvent;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;

public record ApprovalDetailResponse(
        Long approvalId,
        ApprovalType type,
        String changeType,
        String targetName,
        ApprovalStatus status,
        Long contractId,
        Long masterLeaseId,
        Long reportId,
        Long requesterId,
        String requesterName,
        Long assigneeId,
        String assigneeName,
        String rejectReason,
        Long prevApprovalId,
        OffsetDateTime createdAt,
        OffsetDateTime decidedAt,
        Object before,
        Object after,
        List<ApprovalEventResponse> events) {

    // userNames: user_account.id → 이름
    public static ApprovalDetailResponse of(Approval approval, List<ApprovalEvent> events,
                                            Map<Long, String> userNames,
                                            ApprovalTargetSummary target, ApprovalTargetChange change) {
        return new ApprovalDetailResponse(
                approval.getId(),
                approval.getType(),
                target.changeType(),
                target.targetName(),
                approval.getStatus(),
                approval.getContractId(),
                approval.getMasterLeaseId(),
                approval.getReportId(),
                approval.getRequesterId(),
                userNames.get(approval.getRequesterId()),
                approval.getAssigneeId(),
                userNames.get(approval.getAssigneeId()),
                approval.getRejectReason(),
                approval.getPrevApprovalId(),
                approval.getCreatedAt(),
                approval.getDecidedAt(),
                change.before(),
                change.after(),
                events.stream().map(event -> ApprovalEventResponse.of(event, userNames)).toList());
    }
}