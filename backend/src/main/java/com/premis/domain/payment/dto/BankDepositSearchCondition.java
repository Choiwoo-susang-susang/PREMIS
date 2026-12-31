package com.premis.domain.payment.dto;

/*
 * 1230_백종민_입금 목록에서 고른 검색 조건을 받는 요청 DTO 추가
 */

import java.time.LocalDate;
import com.premis.domain.payment.entity.DepositMatchStatus;

// 비운 조건은 검사하지 않는다. from과 to는 입금일임
public record BankDepositSearchCondition(
        DepositMatchStatus matchStatus,
        String virtualAccountNo,
        LocalDate from,
        LocalDate to,
        Long uploadId
) {
    public boolean isPeriodReversed(){
        return from != null && to != null && from.isAfter(to);
    }
}
