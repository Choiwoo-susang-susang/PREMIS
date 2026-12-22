package com.premis.domain.approval.service;

/*
 * 1222_백종민_결재 결과를 대상(계약·마스터리스·보고서)에 반영하는 처리기의 약속
 */

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalType;

// 결재 처리와 같은 트랜잭션에서 불린다. 예외를 던지면 결재 처리도 함께 취소된다
public interface ApprovalTargetHandler {

    // 이 처리기가 맡는 결재 종류. 종류마다 처리기는 1개만 둔다
    ApprovalType type();

    void onApproved(Approval approval);

    void onRejected(Approval approval);

    void onDismissed(Approval approval);
}