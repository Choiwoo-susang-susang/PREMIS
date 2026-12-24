package com.premis.domain.contract.entity;

/*
 * 1223_김주형_계약 갱신 예정 상태 구분 생성
 */

public enum ContractRenewalStatus {
    NONE, // 기록 전
    RENEW, // 갱신 예정
    END, // 종료 예정
    NEW // 신규 예정
}
