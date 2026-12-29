package com.premis.domain.billing.dto;

/*
 * 1229_김주형_청구서 한 줄의 계산 결과를 담는 DTO 생성
 */

import java.math.BigDecimal;

// 임대료면 itemId가 비어 있고, 관리비면 항목 번호가 있다
public record BillingAmount(Long itemId, BigDecimal supplyAmount, BigDecimal vatAmount) {

    public boolean isRent() {
        return itemId == null;
    }
}
