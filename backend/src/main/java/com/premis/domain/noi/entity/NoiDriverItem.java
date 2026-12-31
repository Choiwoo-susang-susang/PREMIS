package com.premis.domain.noi.entity;

/*
* 1231_김암_전월 대비 NOI 증감 원인과 금액을 저장하는 엔티티 구현
 */

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Getter
@Entity
@Table(name = "noi_driver_item", schema = "app")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NoiDriverItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "kpi_id", nullable = false)
    private Long kpiId;

    @Enumerated(EnumType.STRING)
    @Column(name = "driver_type", nullable = false, length = 20)
    private NoiDriverType driverType;

    @Column(name = "contract_id")
    private Long contractId;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal amount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;


    // 계약 때문에 바뀐 금액을 원인으로 만든다. (공실, 렌트프리, 임대료 변경)
    public static NoiDriverItem ofContract(
            Long kpiId,
            NoiDriverType driverType,
            Long contractId,
            BigDecimal amount
    ) {
        NoiDriverItem item = new NoiDriverItem();
        item.kpiId = kpiId;
        item.driverType = driverType;
        item.contractId = contractId;
        item.amount = amount;
        item.createdAt = OffsetDateTime.now();
        return item;
    }

    // 운영비 항목 하나의 증감을 원인으로 만든다. 비용이 늘면 NOI가 줄어드므로 금액은 음수로 받는다.
    public static NoiDriverItem ofExpense(
            Long kpiId,
            Long categoryId,
            BigDecimal amount
    ) {
        NoiDriverItem item = new NoiDriverItem();
        item.kpiId = kpiId;
        item.driverType = NoiDriverType.EXPENSE;
        item.categoryId = categoryId;
        item.amount = amount;
        item.createdAt = OffsetDateTime.now();
        return item;
    }

    // 기타수입의 증감을 원인으로 만든다. 건물 전체 금액이라 계약과 운영비 항목은 비워 둔다.
    public static NoiDriverItem ofOtherIncome (
            Long kpiId,
            BigDecimal amount
    ) {
        NoiDriverItem item = new NoiDriverItem();
        item.kpiId = kpiId;
        item.driverType = NoiDriverType.OTHER_INCOME;
        item.amount = amount;
        item.createdAt = OffsetDateTime.now();
        return item;
    }

}
