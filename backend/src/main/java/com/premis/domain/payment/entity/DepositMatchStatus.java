package com.premis.domain.payment.entity;

/*
 * 1230_백종민_입금을 자동으로 연결했는지 직접 연결했는지 아직인지 구분하는 매칭 상태 추가
 */


public enum DepositMatchStatus {
    AUTO,       // 가상계좌번호로 자동 매칭
    MANUAL,     // 회계 담당이 직접 매칭
    UNMATCHED   // 아직 매칭 안됨

}
