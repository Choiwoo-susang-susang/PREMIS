package com.premis.domain.contract.dto;

/*
 * 1228_김주형_계약 상세 응답 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.building.entity.Unit;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractRenewalStatus;
import com.premis.domain.contract.entity.ContractStatus;
import com.premis.domain.tenant.entity.Tenant;

import java.math.BigDecimal;
import java.util.List;

// 승인 전 계약은 status와 currentCondition이 null이다. 올린 조건은 pendingApproval에 있다
public record ContractDetailResponse(
        Long contractId,
        Long buildingId,
        String buildingName,
        Long unitId,
        String unitNo,
        Long tenantId,
        String tenantName,
        BigDecimal deposit,
        ContractStatus status,
        ContractRenewalStatus renewalStatus,
        ApprovalStatus approvalStatus,
        String virtualAccountNo,
        boolean hasContractFile,
        ContractCondition currentCondition,
        boolean inApproval,
        PendingApproval pendingApproval,
        List<ContractChangeHistory> histories
) {

    // 승인을 기다리는 결재와 그 결재로 올린 조건
    public record PendingApproval(Long approvalId, ContractCondition condition) {
    }

    public static ContractDetailResponse of(Contract contract, Unit unit, Tenant tenant, ContractStatus status,
                                            ContractCondition currentCondition, PendingApproval pendingApproval,
                                            List<ContractChangeHistory> histories) {
        return new ContractDetailResponse(contract.getId(),
                unit.getBuilding().getId(), unit.getBuilding().getName(), unit.getId(), unit.getUnitNo(),
                tenant.getId(), tenant.getCompanyName(), contract.getDeposit(), status,
                contract.getRenewalStatus(), contract.getApprovalStatus(), contract.getVirtualAccountNo(),
                contract.getContractFilePath() != null, currentCondition,
                pendingApproval != null, pendingApproval, histories);
    }
}
