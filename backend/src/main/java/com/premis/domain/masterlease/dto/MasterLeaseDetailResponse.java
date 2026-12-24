package com.premis.domain.masterlease.dto;

/*
 * 1224_김주형_마스터리스 상세 응답 생성
 */

import com.premis.domain.approval.dto.ApprovalEventResponse;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.masterlease.entity.MasterLease;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record MasterLeaseDetailResponse(Long masterLeaseId, LocalDate startDate, LocalDate endDate,
                                        BigDecimal monthlyPayment, BigDecimal deposit,
                                        LocalDate rentFreeStart, LocalDate rentFreeEnd,
                                        ApprovalStatus approvalStatus, String ownerName, boolean hasContractFile,
                                        ApprovalInfo approval) {

    // 가장 최근에 올린 결재
    public record ApprovalInfo(Long approvalId, Long assigneeId, String assigneeName, String reason,
                               List<ApprovalEventResponse> events) {
    }

    public static MasterLeaseDetailResponse of(MasterLease lease, ApprovalInfo approval) {
        return new MasterLeaseDetailResponse(lease.getId(), lease.getStartDate(), lease.getEndDate(),
                lease.getMonthlyPayment(), lease.getDeposit(), lease.getRentFreeStart(), lease.getRentFreeEnd(),
                lease.getApprovalStatus(), lease.getOwner().getName(), lease.getContractFilePath() != null, approval);
    }
}
