package com.premis.domain.noi.entity;

/*
 1216_김암_건물별 월간 수입, 운영비, NOI와 호실 현황을 저장하는 JPA 엔티티 매핑
 */

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Entity
@Table(name = "building_month_kpi", schema = "app")
public class BuildingMonthKpi {

    @Id
    private Long id;

    @Column(name = "building_id")
    private Long buildingId;

    @Column(name = "month")
    private LocalDate month;

    @Column(name = "rent_income")
    private BigDecimal rentIncome;

    @Column(name = "mgmt_income")
    private BigDecimal mgmtIncome;

    @Column(name = "other_income")
    private BigDecimal otherIncome;

    @Column(name = "operating_expense")
    private BigDecimal operatingExpense;

    @Column(name = "noi")
    private BigDecimal noi;

    @Column(name = "landlord_payment")
    private BigDecimal landlordPayment;

    public BigDecimal getSubleaseProfit() {
        if (!Boolean.TRUE.equals(expenseRegistered) || noi == null || landlordPayment == null) {
            return null;
        }
        return noi.subtract(landlordPayment);
    }

    @Column(name = "total_units")
    private Integer totalUnits;

    @Column(name = "vacant_units")
    private Integer vacantUnits;

    @Column(name = "expense_registered")
    private Boolean expenseRegistered;

    @Column(name = "comparable")
    private Boolean comparable;

    @Column(name = "noi_change")
    private BigDecimal noiChange;

    @Column(name = "batch_run_id")
    private Long batchRunId;
}
