package com.premis.domain.billing.dto;

/*
 * 1230_김주형_청구 상세 응답 생성
 */

import com.premis.domain.accounting.dto.JournalEntryDetailResponse;
import com.premis.domain.billing.entity.InvoiceLine;
import com.premis.domain.billing.entity.InvoiceLineType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

// 취소하지 않은 청구는 cancellation이, 전표가 없는 이관 청구는 journal이 null이다
public record InvoiceDetailResponse(
        InvoiceResponse invoice,
        String virtualAccountNo,
        List<Line> lines,
        Cancellation cancellation,
        JournalEntryDetailResponse journal
) {

    // 임대료 줄은 itemName이 null이다. 조정 줄은 금액이 음수일 수 있다
    public record Line(InvoiceLineType lineType, String itemName, LocalDate serviceMonth, boolean adjustment,
                       BigDecimal supplyAmount, BigDecimal vatAmount, BigDecimal amount) {

        public static Line of(InvoiceLine line, String itemName) {
            return new Line(line.getLineType(), itemName, line.getServiceMonth(), line.isAdjustment(),
                    line.getSupplyAmount(), line.getVatAmount(), line.getSupplyAmount().add(line.getVatAmount()));
        }
    }

    public record Cancellation(String cancelledByName, OffsetDateTime cancelledAt, String reason) {
    }
}
