package com.premis.domain.contract.dto;

/*
 * 1222_김주형_호실에 진행 중인 계약과 임차인 생성
 */

import java.time.LocalDate;

// 갱신한 계약이면 startDate는 첫 시작일, endDate는 마지막 종료일이다
public record UnitContract(
        Long contractId,
        LocalDate startDate,
        LocalDate endDate,
        Long tenantId,
        String tenantName
) {
}
