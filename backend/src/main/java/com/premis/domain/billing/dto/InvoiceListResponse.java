package com.premis.domain.billing.dto;

/*
 * 1230_김주형_청구 목록과 합계 응답 생성
 */

import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.util.List;

// 합계는 지금 쪽이 아니라 조건에 맞는 전체 금액이다. 취소한 청구는 뺀다
public record InvoiceListResponse(
        List<InvoiceResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        BigDecimal unpaidAmount
) {

    public static InvoiceListResponse of(Page<InvoiceResponse> invoices, InvoiceTotal total) {
        return new InvoiceListResponse(invoices.getContent(), invoices.getNumber(), invoices.getSize(),
                invoices.getTotalElements(), invoices.getTotalPages(),
                total.totalAmount(), total.paidAmount(), total.unpaidAmount());
    }
}
