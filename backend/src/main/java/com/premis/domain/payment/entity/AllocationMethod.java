package com.premis.domain.payment.entity;

/*
 * 1230_백종민_입금을 청구에 자동으로 나눴는지 직접 나눴는지 구분하는 종류 추가
 */

public enum AllocationMethod {
    AUTO,  // 자동 매칭
    MANUAL // 수동 매칭
}