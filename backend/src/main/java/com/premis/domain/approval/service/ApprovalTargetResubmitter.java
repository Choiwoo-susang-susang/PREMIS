package com.premis.domain.approval.service;

/*
 * 1224_백종민_반려된 결재를 종류마다 다시 올리는 방법을 정한 약속 추가
 */

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalType;

import tools.jackson.databind.JsonNode;

// 결재 처리와 같은 트랜잭션에서 불림.
// 예외를 던지면 새 결재도 함께 취소됨
public interface ApprovalTargetResubmitter {

    // 맡은 결재 종류. 종류마다1개만 둠
    ApprovalType type();

    // 고친 내용(body)를 검사하고 저장한 뒤 새 결재를 돌려줌
    Approval resubmit(Approval rejected, JsonNode body);
}
