package com.premis.domain.payment.dto;

/*
 * 1230_백종민_입금 한 건과 찾은 계약, 이미 쓴 금액을 한 번에 담는 조회 추가
 */

import java.math.BigDecimal;

import com.premis.domain.payment.entity.BankDeposit;

// 계약을 못 찾은 입금은 건물·호실·상호가 null이다. refundedAmount는 환불이 음수라서 0이거나 음수다
public record BankDepositRow(
        BankDeposit deposit,
        String buildingName,
        String unitNo,
        String companyName,
        BigDecimal allocatedAmount,
        BigDecimal refundedAmount
) {

    // 아직 청구에 쓰지 않고 남은 금액. 환불은 원래 입금의 잔액에서 빠지므로 자기 잔액은 0이다
    public BigDecimal balance() {
        return deposit.isRefund()
                ? BigDecimal.ZERO
                : deposit.getAmount().subtract(allocatedAmount).add(refundedAmount);
    }
}