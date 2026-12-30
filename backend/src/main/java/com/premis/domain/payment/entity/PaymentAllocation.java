package com.premis.domain.payment.entity;

/*
 * 1230_백종민_입금을 어느 청구에 얼마씩 나눴는지 저장하는 엔티티 추가
 */

import java.math.BigDecimal;
import java.time.OffsetDateTime;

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

// updated_at이 없는 표라서 BaseEntity를 상속하지 않는다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "payment_allocation", schema = "app")
public class PaymentAllocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deposit_id", nullable = false, updatable = false)
    private Long depositId;

    @Column(name = "invoice_id", nullable = false, updatable = false)
    private Long invoiceId;

    @Column(nullable = false, updatable = false, precision = 15, scale = 0)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private AllocationMethod method;

    // 매칭한 사람. 자동 매칭이면 비어 있다
    @Column(name = "matched_by", updatable = false)
    private Long matchedBy;

    @Column(name = "matched_at", nullable = false, updatable = false)
    private OffsetDateTime matchedAt;

    // 취소해도 지우지 않고 취소한 사람과 시각을 남긴다. 비어 있으면 유효한 배분이다
    @Column(name = "cancelled_by")
    private Long cancelledBy;

    @Column(name = "cancelled_at")
    private OffsetDateTime cancelledAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}