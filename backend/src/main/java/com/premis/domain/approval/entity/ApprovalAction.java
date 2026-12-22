package com.premis.domain.approval.entity;

/*
 * 1221_백종민_결재 이력의 처리 종류 (approval_event.action 허용 값)
 */

public enum ApprovalAction {
    SUBMIT,
    APPROVE,
    REJECT,
    RESUBMIT,
    DISMISS
}
