package com.premis.domain.billing.dto;

/*
 * 1230_김주형_청구 목록의 청구·수납 합계 생성
 */

import java.math.BigDecimal;

public record InvoiceTotal(BigDecimal totalAmount, BigDecimal paidAmount) {

    // 미수금 = 청구한 금액 - 받은 금액
    public BigDecimal unpaidAmount() {
        return totalAmount.subtract(paidAmount);
    }
}
