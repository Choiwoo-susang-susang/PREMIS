package com.premis.domain.contract.dto;

/*
 * 1222_김주형_임차인의 계약 한 줄 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;

import java.time.LocalDate;

// 갱신한 계약이면 startDate는 첫 시작일, endDate는 마지막 종료일이다. 승인 대기 계약은 기간이 null이다
public record TenantContract(
        Long contractId,
        String buildingName,
        String unitNo,
        LocalDate startDate,
        LocalDate endDate,
        ApprovalStatus approvalStatus
) {
}
