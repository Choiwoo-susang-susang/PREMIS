package com.premis.domain.approval.dto;


/*
 * 1221_백종민_결재함 목록 한 줄 (API-59)
 * 1223_백종민_결재함 한중레 올린  종류와 대상 이름 추가
 */


import java.time.OffsetDateTime;
import java.util.Map;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;



public record ApprovalResponse( Long approvalId, ApprovalType type, String changeType, String targetName,
                                ApprovalStatus status, Long contractId, Long masterLeaseId,
                                Long reportId, Long requesterId, String requesterName, Long assigneeId, String assigneeName,
                                OffsetDateTime createdAt, OffsetDateTime decidedAt) {

    // userNames: user_account.id → 이름
    public static ApprovalResponse of(Approval approval, Map<Long, String> userNames, ApprovalTargetSummary target) {
        return new ApprovalResponse( approval.getId(), approval.getType(), target.changeType(), target.targetName(),
                approval.getStatus(), approval.getContractId(), approval.getMasterLeaseId(),
                approval.getReportId(), approval.getRequesterId(), userNames.get(approval.getRequesterId()), approval.getAssigneeId(),
                userNames.get(approval.getAssigneeId()), approval.getCreatedAt(), approval.getDecidedAt());
    }

}