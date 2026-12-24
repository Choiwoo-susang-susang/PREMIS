package com.premis.domain.contract.entity;

/*
 * 1222_백종민_신규·갱신·변경·정정을 구분하는 계약 결재 종류 추가
 */

public enum ContractChangeType {
    NEW,        // 신규
    RENEWAL,    // 갱신: 끝나는 다음 날부터 새 조건
    CHANGE,     // 변경: 계약 기간 중 어느 달 1일부터 새 조건
    CORRECTION  // 정정: 잘못 입력한 조건을 고침
}