package com.premis.domain.billing.dto;

/*
 * 1230_김주형_청구 목록 한 줄 생성
 */

import com.premis.domain.billing.entity.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record InvoiceResponse(
        Long invoiceId,
        Long contractId,
        String buildingName,
        String unitNo,
        String tenantName,
        LocalDate billingMonth,
        LocalDate dueDate,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        InvoiceStatus status
) {
}
