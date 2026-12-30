package com.premis.domain.billing.dto;

/*
 * 1230_백종민_아직 다 받지 못한 청구와 남은 금액을 담는 응답 DTO 추가
 */

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import com.premis.domain.billing.entity.InvoiceStatus;

public record UnpaidInvoiceResponse(
        Long invoiceId,
        Long contractId,
        String buildingName,
        String unitNo,
        String companyName,
        String virtualAccountNo,
        YearMonth billingMonth,
        LocalDate dueDate,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        BigDecimal unpaidAmount,
        InvoiceStatus status
) {

    // 조회 결과로 만들 때 쓴다. 청구월은 날짜에서 월만 남기고, 남은 금액은 여기서 계산한다
    public UnpaidInvoiceResponse(Long invoiceId, Long contractId, String buildingName, String unitNo,
                                 String companyName, String virtualAccountNo, LocalDate billingMonth,
                                 LocalDate dueDate, BigDecimal totalAmount, BigDecimal paidAmount,
                                 InvoiceStatus status) {
        this(invoiceId, contractId, buildingName, unitNo, companyName, virtualAccountNo,
                YearMonth.from(billingMonth), dueDate, totalAmount, paidAmount,
                totalAmount.subtract(paidAmount), status);
    }
}