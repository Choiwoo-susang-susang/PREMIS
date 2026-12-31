package com.premis.domain.payment.dto;

/*
 * 1230_백종민_입금 목록에 보여 줄 한 줄을 담는 응답 DTO 추가
 */

import java.math.BigDecimal;
import java.time.LocalDate;

import com.premis.domain.payment.entity.BankDeposit;
import com.premis.domain.payment.entity.DepositMatchStatus;

// 계약을 못 찾은 입금은 matchedContractId, 건물, 호실, 상호가 null이다
public record BankDepositResponse(
        Long depositId,
        LocalDate depositDate,
        String virtualAccountNo,
        String depositorName,
        BigDecimal amount,
        DepositMatchStatus matchStatus,
        Long matchedContractId,
        String buildingName,
        String unitNo,
        String companyName,
        UnmatchedReason unmatchedReason,
        BigDecimal balance,
        Long refundOfId
) {

    public static BankDepositResponse of(BankDepositRow row) {
        BankDeposit deposit = row.deposit();
        return new BankDepositResponse(deposit.getId(), deposit.getDepositDate(), deposit.getVirtualAccountNo(),
                deposit.getDepositorName(), deposit.getAmount(), deposit.getMatchStatus(), deposit.getContractId(),
                row.buildingName(), row.unitNo(), row.companyName(), UnmatchedReason.of(deposit),
                row.balance(), deposit.getRefundOfId());
    }
}