package com.premis.domain.building.dto;

/*
 * 1228_김주형_건물 상세에 보여 줄 현재 마스터리스 요약 생성
 */

import com.premis.domain.masterlease.entity.MasterLease;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CurrentMasterLease(Long masterLeaseId, LocalDate startDate, LocalDate endDate,
                                 BigDecimal monthlyPayment, BigDecimal deposit,
                                 LocalDate rentFreeStart, LocalDate rentFreeEnd, boolean hasContractFile) {

    public static CurrentMasterLease from(MasterLease lease) {
        return new CurrentMasterLease(lease.getId(), lease.getStartDate(), lease.getEndDate(),
                lease.getMonthlyPayment(), lease.getDeposit(), lease.getRentFreeStart(), lease.getRentFreeEnd(),
                lease.getContractFilePath() != null);
    }
}
