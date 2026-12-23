package com.premis.domain.approval.dto;

/*
 * 1223_백종민_결재함 한 줄에 보여 줄 올린 종류와 대상 이름을 담는 응답 DTO 추가
 */

public record ApprovalTargetSummary(String changeType, String targetName) {

    // 아직 조회기가 없는 종류(마스터리스, 보고서)에 쓴다
    public static final ApprovalTargetSummary EMPTY = new ApprovalTargetSummary(null, null);

}
