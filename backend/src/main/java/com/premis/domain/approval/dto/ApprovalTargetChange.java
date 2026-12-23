package com.premis.domain.approval.dto;

/*
 * 1223_백종민_결재 상세에 보여 줄 기존 조건과 새 조건을 담는 응답 DTO 추가
 */

// 계약과 마스터리스는 조건의 항목이 서로 달라서 Object로 받는다
public record ApprovalTargetChange(Object before, Object after) {

    public static final ApprovalTargetChange EMPTY = new ApprovalTargetChange(null, null);
}