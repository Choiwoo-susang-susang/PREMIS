package com.premis.domain.accounting.entity;

/*
 * 1222_이관용_계정과목 값 정의하는 enum 클래스
 */


import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum JournalAccount {
    // 청구·입금·임대인 지급액 전표
    BANK_DEPOSIT("103", "보통예금"),
    RECEIVABLE("120", "미수금"),
    PAYABLE("253", "미지급금"),
    VAT_PAYABLE("255", "부가세예수금"),
    RENT_REVENUE("401", "임대수익"),
    MGMT_REVENUE("402", "관리비수익"),
    LEASE_EXPENSE("819", "지급임차료"),

    // 운영비 전표
    BUILDING("202", "건물"),
    UTILITY_EXPENSE("815", "수도광열비"),
    TAX_EXPENSE("817", "세금과공과"),
    REPAIR_EXPENSE("820", "수선비"),
    INSURANCE_EXPENSE("821", "보험료"),
    SERVICE_EXPENSE("831", "지급수수료"),

    // 아직 자동 전표에 쓰지 않는다
    LEASE_DEPOSIT("294", "임대보증금");

    private final String code;
    private final String accountName;
}
