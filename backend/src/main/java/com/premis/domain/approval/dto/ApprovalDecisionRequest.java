package com.premis.domain.approval.dto;

/*
 * 1222_백종민_반려·기각 요청 본문 (API-62·100, 사유 필수)
 */

import jakarta.validation.constraints.NotBlank;

public record ApprovalDecisionRequest(
        @NotBlank(message =  "사유를 입력해 주세요.")
        String reason) {
}
