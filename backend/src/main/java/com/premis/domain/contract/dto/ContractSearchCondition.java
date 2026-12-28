package com.premis.domain.contract.dto;

/*
 * 1227_김주형_계약 목록 검색 조건 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.contract.entity.ContractRenewalStatus;
import com.premis.domain.contract.entity.ContractStatus;

import java.time.LocalDate;

// 비운 조건은 검사하지 않는다. approvalStatus를 비우면 승인과 승인 대기만 찾는다
public record ContractSearchCondition(
        Long buildingId,
        Long tenantId,
        ContractStatus status,
        ContractRenewalStatus renewalStatus,
        ApprovalStatus approvalStatus,
        LocalDate from,
        LocalDate to
) {
}
