package com.premis.domain.payment.dto;

/*
 * 1230_백종민_입금이 매칭되지 않은 이유를 알려 주는 종류 추가
 */

import com.premis.domain.payment.entity.BankDeposit;
import com.premis.domain.payment.entity.DepositMatchStatus;

public enum UnmatchedReason {
    NO_VIRTUAL_ACCOUNT,      // 가상계좌번호 없음
    UNKNOWN_VIRTUAL_ACCOUNT; // 일치하는 계약 없음

    // DB에 저장하지 않고 조회할 때마다 정한다. 알려 줄 사유가 없으면 null
    public static UnmatchedReason of(BankDeposit deposit) {
        if (deposit.isRefund() || deposit.getMatchStatus() != DepositMatchStatus.UNMATCHED) {
            return null;
        }
        if (deposit.getVirtualAccountNo() == null) {
            return NO_VIRTUAL_ACCOUNT;
        }
        return deposit.getContractId() == null ? UNKNOWN_VIRTUAL_ACCOUNT : null;
    }
}