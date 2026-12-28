package com.premis.domain.contract.dto;

/*
 * 1227_김주형_계약 목록 조회 결과 한 줄 생성 (기간·임대료 제외)
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.contract.entity.ContractRenewalStatus;

import java.math.BigDecimal;

public record ContractRow(
        Long contractId,
        String buildingName,
        String unitNo,
        String tenantName,
        BigDecimal deposit,
        ContractRenewalStatus renewalStatus,
        ApprovalStatus approvalStatus,
        String virtualAccountNo
) {
}
