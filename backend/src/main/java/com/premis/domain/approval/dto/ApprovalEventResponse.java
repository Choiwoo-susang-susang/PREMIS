package com.premis.domain.approval.dto;

/*
 * 1222_백종민_결재 이력 한 줄 (API-60)
 */

import java.time.OffsetDateTime;
import java.util.Map;

import com.premis.domain.approval.entity.ApprovalAction;
import com.premis.domain.approval.entity.ApprovalEvent;

public record ApprovalEventResponse(
        ApprovalAction action,
        Long actorId,
        String actorName,
        String comment,
        OffsetDateTime createdAt) {

    public static ApprovalEventResponse of(ApprovalEvent event, Map<Long, String> userNames) {
        return new ApprovalEventResponse(
                event.getAction(),
                event.getActorId(),
                userNames.get(event.getActorId()),
                event.getComment(),
                event.getCreatedAt());
    }
}