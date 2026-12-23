package com.premis.domain.accounting.entity;

/*
 * 1222_이관용_전표 종류 생성
 */

public enum JournalEntryType {
    CHARGE,   // 청구
    RECEIPT,  // 수납
    EXPENSE   // 운영비 (임대인 지급액 포함)
}
