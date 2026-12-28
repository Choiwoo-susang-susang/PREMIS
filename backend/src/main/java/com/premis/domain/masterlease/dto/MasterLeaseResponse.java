package com.premis.domain.masterlease.dto;

/*
 * 1224_김주형_마스터리스 목록 한 줄 응답 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.masterlease.entity.MasterLease;

import java.math.BigDecimal;
import java.time.LocalDate;

// 목록의 유효·종료 표시는 isEffective와 종료일로 화면에서 정한다
public record MasterLeaseResponse(Long masterLeaseId, LocalDate startDate, LocalDate endDate,
                                  BigDecimal monthlyPayment, BigDecimal deposit,
                                  LocalDate rentFreeStart, LocalDate rentFreeEnd,
                                  ApprovalStatus approvalStatus, boolean isEffective, boolean hasContractFile) {

    public static MasterLeaseResponse of(MasterLease lease, LocalDate today) {
        return new MasterLeaseResponse(lease.getId(), lease.getStartDate(), lease.getEndDate(),
                lease.getMonthlyPayment(), lease.getDeposit(), lease.getRentFreeStart(), lease.getRentFreeEnd(),
                lease.getApprovalStatus(), lease.isEffectiveOn(today), lease.getContractFilePath() != null);
    }
}
