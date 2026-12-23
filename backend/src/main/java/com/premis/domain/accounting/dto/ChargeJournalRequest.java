package com.premis.domain.accounting.dto;

/*
 * 1223_이관용_청구 전표를 만들 때 사용되는 값들 정의
 */

import java.math.BigDecimal;
import java.time.YearMonth;

public record ChargeJournalRequest(
        Long invoiceId,
        Long buildingId,
        YearMonth billingMonth,
        BigDecimal totalAmount,       // 청구 합계 (부가세 포함)
        BigDecimal rentSupplyAmount,  // 임대료 공급가액 합
        BigDecimal mgmtSupplyAmount,  // 관리비 공급가액 합
        BigDecimal vatAmount          // 부가세 합
) {
}