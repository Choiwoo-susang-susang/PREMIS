package com.premis.domain.billing.entity;

/*
 * 1229_김주형_청구 항목 줄 엔티티 생성
 */

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;

// 청구서 안의 한 줄. 임대료는 한 줄, 관리비는 항목마다 한 줄이다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "invoice_line", schema = "app")
public class InvoiceLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_id", nullable = false, updatable = false)
    private Long invoiceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "line_type", nullable = false, updatable = false, length = 10)
    private InvoiceLineType lineType;

    // 관리비 항목 번호. 임대료 줄은 비어 있다
    @Column(name = "item_id", updatable = false)
    private Long itemId;

    // 어느 달 금액인지. 조정 줄은 청구월보다 앞선 달이다
    @Column(name = "service_month", nullable = false, updatable = false)
    private LocalDate serviceMonth;

    @Column(name = "is_adjustment", nullable = false, updatable = false)
    private boolean adjustment;

    @Column(name = "supply_amount", nullable = false, updatable = false, precision = 15, scale = 0)
    private BigDecimal supplyAmount;

    @Column(name = "vat_amount", nullable = false, updatable = false, precision = 15, scale = 0)
    private BigDecimal vatAmount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public static InvoiceLine rent(Long invoiceId, YearMonth serviceMonth,
                                   BigDecimal supplyAmount, BigDecimal vatAmount) {
        return new InvoiceLine(invoiceId, InvoiceLineType.RENT, null, serviceMonth, supplyAmount, vatAmount);
    }

    public static InvoiceLine mgmt(Long invoiceId, Long itemId, YearMonth serviceMonth,
                                   BigDecimal supplyAmount, BigDecimal vatAmount) {
        return new InvoiceLine(invoiceId, InvoiceLineType.MGMT, itemId, serviceMonth, supplyAmount, vatAmount);
    }

    // 지난달 임대료가 바뀌었는데 예전 임대료로 청구했을 때, 그 차액을 넣는 줄
    // 임대료가 낮아졌으면 빼 주고(-), 올랐으면 더 받는다(+)
    public static InvoiceLine adjustment(Long invoiceId, Long itemId, YearMonth serviceMonth,
                                         BigDecimal supplyAmount, BigDecimal vatAmount) {
        InvoiceLineType lineType = itemId == null ? InvoiceLineType.RENT : InvoiceLineType.MGMT;
        InvoiceLine line = new InvoiceLine(invoiceId, lineType, itemId, serviceMonth, supplyAmount, vatAmount);
        line.adjustment = true;
        return line;
    }

    private InvoiceLine(Long invoiceId, InvoiceLineType lineType, Long itemId, YearMonth serviceMonth,
                        BigDecimal supplyAmount, BigDecimal vatAmount) {
        this.invoiceId = invoiceId;
        this.lineType = lineType;
        this.itemId = itemId;
        this.serviceMonth = serviceMonth.atDay(1);
        this.adjustment = false;
        this.supplyAmount = supplyAmount;
        this.vatAmount = vatAmount;
        this.createdAt = OffsetDateTime.now();
    }
}
