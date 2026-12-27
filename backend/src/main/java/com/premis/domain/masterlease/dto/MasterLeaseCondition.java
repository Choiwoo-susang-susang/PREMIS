package com.premis.domain.masterlease.dto;

/*
 * 1227_백종민_결재 상세에 보여 줄 마스터리스 조건을 담는 응답 DTO 추가
 */

import java.math.BigDecimal;
import java.time.LocalDate;

import com.premis.domain.masterlease.entity.MasterLease;

public record MasterLeaseCondition(
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal monthlyPayment,
        BigDecimal deposit,
        LocalDate rentFreeStart,
        LocalDate rentFreeEnd) {

    public static MasterLeaseCondition of(MasterLease lease) {
        return new MasterLeaseCondition(lease.getStartDate(), lease.getEndDate(), lease.getMonthlyPayment(),
                lease.getDeposit(), lease.getRentFreeStart(), lease.getRentFreeEnd());
    }
}