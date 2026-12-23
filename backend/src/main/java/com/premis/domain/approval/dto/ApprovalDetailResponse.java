package com.premis.domain.approval.dto;

/*
 * 1222_백종민_결재 상세와 처리 결과 (API-60·61·62·100)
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
        List<ApprovalEventResponse> events) {

    // userNames: user_account.id → 이름
    public static ApprovalDetailResponse of(Approval approval, List<ApprovalEvent> events,
                                            Map<Long, String> userNames) {
        return new ApprovalDetailResponse(
                approval.getId(),
                approval.getType(),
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
                events.stream().map(event -> ApprovalEventResponse.of(event, userNames)).toList());
    }
}