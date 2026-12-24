package com.premis.domain.contract.dto;

/*
 * 1223_백종민_승인으로 계약이 바뀔 때 감사 로그에 남길 이전 조건과 새 조건을 담는 DTO 추가
 */

public record ContractChangeLog(Long contractTermId, ContractCondition before, ContractCondition after) {

    // 감사 로그의 대상 종류. 대상 번호는 결재로 올린 내용(contract_change_request)의 번호다
    public static final String TARGET_TYPE = "CONTRACT_CHANGE_REQUEST";
}