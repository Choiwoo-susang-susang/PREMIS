package com.premis.domain.contract.dto;
/*
 * 1229_백종민_신규 계약을 다시 올릴 때 감사 로그에 남길 고치기 전 보증금과 고친 보증금을 담는 DTO 추가
 */


import java.math.BigDecimal;

public record ContractResubmitLog(Long rejectedApprovalId, BigDecimal beforeDeposit, BigDecimal afterDeposit) {

    // 감사 로그의 대상 종류. 대상 번호는 계약 번호다
    public static final String TARGET_TYPE = "CONTRACT";
}