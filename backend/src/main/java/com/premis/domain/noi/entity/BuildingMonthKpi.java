package com.premis.domain.noi.entity;

/*
 1216_김암_건물별 월간 수입, 운영비, NOI와 호실 현황을 저장하는 JPA 엔티티 매핑
 */

import com.premis.domain.noi.dto.MonthlyKpiInput;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Entity
@Table(name = "building_month_kpi", schema = "app", uniqueConstraints = @UniqueConstraint(columnNames = {"building_id", "month"}))
public class BuildingMonthKpi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "building_id", nullable = false)
    private Long buildingId;

    @Column(name = "month", nullable = false)
    private LocalDate month;

    @Builder.Default
    @Column(name = "rent_income", nullable = false, precision = 15, scale = 0)
    private BigDecimal rentIncome = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "mgmt_income", nullable = false, precision = 15, scale = 0)
    private BigDecimal mgmtIncome = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "other_income", nullable = false, precision = 15, scale = 0)
    private BigDecimal otherIncome = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "operating_expense", nullable = false, precision = 15, scale = 0)
    private BigDecimal operatingExpense = BigDecimal.ZERO;

    @Column(name = "noi", nullable = false, precision = 15, scale = 0)
    private BigDecimal noi;

    @Column(name = "lease_payment", nullable = false, precision = 15, scale = 0)
    private BigDecimal leasePayment;

    @Column(name = "sublease_profit", nullable = false, precision = 15, scale = 0)
    private BigDecimal subleaseProfit;

    @Builder.Default
    @Column(name = "full_occupancy_income", nullable = false, precision = 15, scale = 0)
    private BigDecimal fullOccupancyIncome = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "vacancy_loss", nullable = false, precision = 15, scale = 0)
    private BigDecimal vacancyLoss = BigDecimal.ZERO;

    @Column(name = "breakeven_occupancy", precision = 6, scale = 2)
    private BigDecimal breakevenOccupancy;

    @Builder.Default
    @Column(name = "target_missing_units", nullable = false)
    private Integer targetMissingUnits = 0;

    @Builder.Default
    @Column(name = "master_lease_registered", nullable = false)
    private Boolean masterLeaseRegistered = false;

    @ColumnDefault("CURRENT_TIMESTAMP")
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "total_units", nullable = false)
    private Integer totalUnits;

    @Column(name = "vacant_units", nullable = false)
    private Integer vacantUnits;

    @Column(name = "expense_registered", nullable = false)
    private Boolean expenseRegistered;

    @Column(name = "comparable", nullable = false)
    private Boolean comparable;

    @Column(name = "noi_change", precision = 15, scale = 0)
    private BigDecimal noiChange;

    @Column(name = "batch_run_id")
    private Long batchRunId;

    // DB에는 미등록 지급액도 0으로 저장하므로 등록 여부로 실제 면제와 구분한다.
    public BigDecimal getLeasePayment() {
        return Boolean.TRUE.equals(masterLeaseRegistered) ? leasePayment : null;
    }

    public BigDecimal getSubleaseProfit() {
        if (!Boolean.TRUE.equals(expenseRegistered) || noi == null || getLeasePayment() == null) {
            return null;
        }
        return subleaseProfit != null ? subleaseProfit : noi.subtract(leasePayment);
    }

    // DB의 CHECK 제약에 맞춰 저장한다. 미등록 상태의 손익은 응답에서 숨긴다.
    @PrePersist
    @PreUpdate
    private void prepareSubleaseProfit() {
        if (leasePayment == null && Boolean.FALSE.equals(masterLeaseRegistered)) {
            leasePayment = BigDecimal.ZERO;
        }
        if (noi == null || leasePayment == null) {
            throw new IllegalStateException("월별 KPI 저장에는 NOI와 등록된 계약의 지급액이 필요합니다.");
        }
        subleaseProfit = noi.subtract(leasePayment);
    }

    public void updateMonthlyKpi(
            MonthlyKpiInput input,
            BigDecimal recalculatedNoi,
            BigDecimal breakevenOccupancy
    ) {
        this.rentIncome = input.rentIncome();
        this.mgmtIncome = input.mgmtIncome();
        this.otherIncome = input.otherIncome();
        this.operatingExpense = input.operatingExpense();
        this.noi = recalculatedNoi;
        this.totalUnits = input.totalUnits();
        this.vacantUnits = input.vacantUnits();
        this.expenseRegistered = input.expenseRegistered();
        this.leasePayment = input.leasePayment();
        this.masterLeaseRegistered = input.masterLeaseRegistered();
        this.fullOccupancyIncome = input.fullOccupancyIncome();
        this.vacancyLoss = input.vacancyLoss();
        this.targetMissingUnits = input.targetMissingUnits();
        this.breakevenOccupancy = breakevenOccupancy;
        this.comparable = false;
        this.noiChange = null;
        this.subleaseProfit = null;
    }

    public void updateNoiChange(
            boolean comparable,
            BigDecimal noiChange
    ) {
        this.comparable = comparable;
        this.noiChange = noiChange;
    }
}
