package com.premis.domain.billing.entity;

/*
 * 1229_김주형_청구가 만들어진 경로 구분 생성
 */

public enum InvoiceSource {
    BATCH, // 월 청구 자동 생성
    LEGACY // 기존 엑셀에서 이관
}
