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

    // 기준월. 매월 1일로 저장한다.
    @Column(name = "month", nullable = false)
    private LocalDate month;

    // 임대료 수입
    @Builder.Default
    @Column(name = "rent_income", nullable = false, precision = 15, scale = 0)
    private BigDecimal rentIncome = BigDecimal.ZERO;

    // 관리비 수입
    @Builder.Default
    @Column(name = "mgmt_income", nullable = false, precision = 15, scale = 0)
    private BigDecimal mgmtIncome = BigDecimal.ZERO;

    // 기타 수입
    @Builder.Default
    @Column(name = "other_income", nullable = false, precision = 15, scale = 0)
    private BigDecimal otherIncome = BigDecimal.ZERO;

    // 운영비. 임대인 지급액은 포함하지 않는다.
    @Builder.Default
    @Column(name = "operating_expense", nullable = false, precision = 15, scale = 0)
    private BigDecimal operatingExpense = BigDecimal.ZERO;

    // 순영업소득 = 임대료 + 관리비 + 기타 수입 - 운영비
    @Column(name = "noi", nullable = false, precision = 15, scale = 0)
    private BigDecimal noi;

    // 임대인에게 지급하는 금액
    @Column(name = "lease_payment", nullable = false, precision = 15, scale = 0)
    private BigDecimal leasePayment;

    // 전대 손익 = NOI - 임대인 지급액
    @Column(name = "sublease_profit", nullable = false, precision = 15, scale = 0)
    private BigDecimal subleaseProfit;

    // 만실 수입. 활성 호실 전체의 목표 임대료 합계다.
    @Builder.Default
    @Column(name = "full_occupancy_income", nullable = false, precision = 15, scale = 0)
    private BigDecimal fullOccupancyIncome = BigDecimal.ZERO;

    // 공실 손실. 월말에 비어 있는 호실의 목표 임대료 합계다.
    @Builder.Default
    @Column(name = "vacancy_loss", nullable = false, precision = 15, scale = 0)
    private BigDecimal vacancyLoss = BigDecimal.ZERO;

    // 손익분기 입주율(%). 계산할 수 없으면 null이고 100%를 넘을 수 있다.
    @Column(name = "breakeven_occupancy", precision = 6, scale = 2)
    private BigDecimal breakevenOccupancy;

    // 목표 임대료를 입력하지 않은 활성 호실 수
    @Builder.Default
    @Column(name = "target_missing_units", nullable = false)
    private Integer targetMissingUnits = 0;

    // 임대인 지급액 등록 여부
    @Builder.Default
    @Column(name = "master_lease_registered", nullable = false)
    private Boolean masterLeaseRegistered = false;

    @ColumnDefault("CURRENT_TIMESTAMP")
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    // 전체 활성 호실 수
    @Column(name = "total_units", nullable = false)
    private Integer totalUnits;

    // 월말 기준 공실 수
    @Column(name = "vacant_units", nullable = false)
    private Integer vacantUnits;

    // 운영비 등록 여부. 0원으로 등록한 것과 미등록을 구분한다.
    @Column(name = "expense_registered", nullable = false)
    private Boolean expenseRegistered;

    // 전월 NOI와 비교할 수 있는지 여부
    @Column(name = "comparable", nullable = false)
    private Boolean comparable;

    // 전월 대비 NOI 증감액. 비교할 수 없으면 null이다.
    @Column(name = "noi_change", precision = 15, scale = 0)
    private BigDecimal noiChange;

    // 이 KPI를 집계한 배치 실행 ID
    @Column(name = "batch_run_id")
    private Long batchRunId;

    // DB에는 미등록 지급액도 0으로 저장하므로 등록 여부로 실제 면제와 구분한다.
    public BigDecimal getLeasePayment() {
        return Boolean.TRUE.equals(masterLeaseRegistered) ? leasePayment : null;
    }

    // 운영비나 임대인 지급액이 미등록이면 손익을 알 수 없으므로 null을 반환한다.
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

    // 재집계한 값으로 덮어쓴다. 전월 비교 정보는 비워 두고 updateNoiChange에서 다시 채운다.
    // 전대 손익도 비워 두면 저장 직전에 새 NOI로 다시 계산된다.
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

    // 전월과 비교 가능한지와 NOI 증감액을 반영한다.
    public void updateNoiChange(
            boolean comparable,
            BigDecimal noiChange
    ) {
        this.comparable = comparable;
        this.noiChange = noiChange;
    }
}
