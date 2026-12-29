package com.premis.domain.billing.entity;

/*
 * 1229_김주형_청구 수납 상태 구분 생성
 */

public enum InvoiceStatus {
    UNPAID, // 미납
    PARTIAL, // 일부 납부
    PAID, // 완납
    CANCELLED // 취소
}
