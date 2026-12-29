/*
 1229_김암_배치 작업 종류(월 청구, 월마감, 임대인 지급액)를 구분하는 enum 구현
 */

package com.premis.batch.admin;

public enum BatchJobType {
    MONTHLY_BILLING,  // 월 청구
    MONTH_CLOSE, // 월마감
    LEASE_PAYMENT //임대인 지급액
}
