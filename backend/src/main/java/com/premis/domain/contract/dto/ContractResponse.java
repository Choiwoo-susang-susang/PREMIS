package com.premis.domain.contract.dto;

/*
 * 1227_김주형_계약 목록 한 줄 응답 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.contract.entity.ContractRenewalStatus;
import com.premis.domain.contract.entity.ContractStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

// 승인 전 계약은 아직 계약 조건이 없어서 기간, 임대료, 계약 상태가 null이다
public record ContractResponse(
        Long contractId,
        String buildingName,
        String unitNo,
        String tenantName,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal rent,
        BigDecimal deposit,
        ContractStatus status,
        ContractRenewalStatus renewalStatus,
        ApprovalStatus approvalStatus,
        String virtualAccountNo
) {

    public static ContractResponse of(ContractRow row, LocalDate startDate, LocalDate endDate,
                                      BigDecimal rent, ContractStatus status) {
        return new ContractResponse(row.contractId(), row.buildingName(), row.unitNo(), row.tenantName(),
                startDate, endDate, rent, row.deposit(), status,
                row.renewalStatus(), row.approvalStatus(), row.virtualAccountNo());
    }
}
