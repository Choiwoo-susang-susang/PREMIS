package com.premis.domain.contract.entity;

/*
 * 1227_김주형_계약 기간으로 정하는 계약 상태 생성
 */

import java.time.LocalDate;
import java.time.LocalDateTime;

public enum ContractStatus {
    BEFORE_START, // 시작 전
    ACTIVE, // 진행
    ENDED; // 종료

    // 시작일과 종료일 당일은 진행으로 본다
    public static ContractStatus of(LocalDate startDate, LocalDate endDate, LocalDate today) {
        if (today.isBefore(startDate)) {
            return BEFORE_START;
        }
        return today.isAfter(endDate) ? ENDED : ACTIVE;
    }
}
