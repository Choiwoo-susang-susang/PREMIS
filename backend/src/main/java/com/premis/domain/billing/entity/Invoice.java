package com.premis.domain.billing.entity;

/*
 * 1229_김주형_월 청구 엔티티 생성
 * 1230_김주형_취소 정보 추가
 */

import com.premis.global.common.BaseEntity;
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

// 계약 1건의 한 달 청구서. 임대료와 관리비 줄은 InvoiceLine에 있다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "invoice", schema = "app")
public class Invoice extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_id", nullable = false, updatable = false)
    private Long contractId;

    @Column(name = "contract_term_id", nullable = false, updatable = false)
    private Long contractTermId;
    
    // 청구월. DB에는 그 달 1일로 지정
    @Column(name = "billing_month", nullable = false, updatable = false)
    private LocalDate billingMonth;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    // 부가세를 포함한 합계
    @Column(name = "total_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal totalAmount;

    @Column(name = "paid_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal paidAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private InvoiceStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private InvoiceSource source;

    // 이 청구서를 만든 배치 실행 번호
    @Column(name = "batch_run_id", updatable = false)
    private Long batchRunId;

    // 취소한 청구만 값이 있다
    @Column(name = "cancelled_by")
    private Long cancelledBy;

    @Column(name = "cancelled_at")
    private OffsetDateTime cancelledAt;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    // 월 청구로 만든 청구서는 미납으로 시작하고, 납부기한은 청구월 말일이다
    public Invoice(Long contractId, Long contractTermId, YearMonth billingMonth, BigDecimal totalAmount,
                   Long batchRunId) {
        this.contractId = contractId;
        this.contractTermId = contractTermId;
        this.billingMonth = billingMonth.atDay(1);
        this.dueDate = billingMonth.atEndOfMonth();
        this.totalAmount = totalAmount;
        this.paidAmount = BigDecimal.ZERO;
        this.status = InvoiceStatus.UNPAID;
        this.source = InvoiceSource.BATCH;
        this.batchRunId = batchRunId;
    }
}
