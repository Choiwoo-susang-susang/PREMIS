package com.premis.domain.masterlease.entity;

/*
 * 1224_김주형_마스터리스 계약 엔티티 생성
 * 1227_김주형_계약서 파일 경로 변경 추가
 * 1227_백종민_결재 결과를 반영하고 반려된 조건을 고치는 메서드 추가
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.building.entity.Building;
import com.premis.domain.building.entity.Owner;
import com.premis.global.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "master_lease", schema = "app")
public class MasterLease extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "building_id", nullable = false, updatable = false)
    private Building building;

    // 등록할 때 건물의 소유주로 채운다
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false)
    private Owner owner;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    // 리얼코가 소유주에게 매달 내는 금액
    @Column(name = "monthly_payment", nullable = false, precision = 15, scale = 0)
    private BigDecimal monthlyPayment;

    @Column(nullable = false, precision = 15, scale = 0)
    private BigDecimal deposit;

    @Column(name = "rent_free_start")
    private LocalDate rentFreeStart;

    @Column(name = "rent_free_end")
    private LocalDate rentFreeEnd;

    @Column(name = "contract_file_path", length = 500)
    private String contractFilePath;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 10)
    private ApprovalStatus approvalStatus;

    @Column(name = "created_by", updatable = false)
    private Long createdBy;

    public MasterLease(Building building, LocalDate startDate, LocalDate endDate, BigDecimal monthlyPayment,
                       BigDecimal deposit, LocalDate rentFreeStart, LocalDate rentFreeEnd, Long createdBy) {
        this.building = building;
        this.owner = building.getOwner();
        this.startDate = startDate;
        this.endDate = endDate;
        this.monthlyPayment = monthlyPayment;
        this.deposit = deposit;
        this.rentFreeStart = rentFreeStart;
        this.rentFreeEnd = rentFreeEnd;
        this.createdBy = createdBy;
        this.approvalStatus = ApprovalStatus.PENDING;
    }

    public void changeContractFile(String contractFilePath) {
        this.contractFilePath = contractFilePath;
    }

    // 승인됐고, 그 날짜가 계약 기간 안에 있는지
    public boolean isEffectiveOn(LocalDate date) {
        return approvalStatus == ApprovalStatus.APPROVED && !date.isBefore(startDate) && !date.isAfter(endDate);
    }

    public void changeApprovalStatus(ApprovalStatus approvalStatus) {
        this.approvalStatus =  approvalStatus;
    }

    // 기간 중 변경 : 새 마스터리스가 시작하기 전날로 끝냄
    public void endBefore(LocalDate nextStart) {
        this.endDate = nextStart.minusDays(1);
        cutRentFree();
    }

    // 재상신: 반려된 조건을 고치고 승인 대기로 되돌린다. 건물과 소유주는 그대로다
    public void revise(LocalDate startDate, LocalDate endDate, BigDecimal monthlyPayment,
                       BigDecimal deposit, LocalDate rentFreeStart, LocalDate rentFreeEnd) {
        this.startDate = startDate;
        this.endDate = endDate;
        this.monthlyPayment = monthlyPayment;
        this.deposit = deposit;
        this.rentFreeStart = rentFreeStart;
        this.rentFreeEnd = rentFreeEnd;
        this.approvalStatus = ApprovalStatus.PENDING;
    }

    // 렌트프리는 계약 기간 안에 있어야 하므로 줄어든 종료일에 맞춘다
    private void cutRentFree() {
        if (rentFreeEnd == null || !rentFreeEnd.isAfter(endDate)) {
            return;
        }
        boolean startsAfterEnd = rentFreeStart.isAfter(endDate);
        this.rentFreeStart = startsAfterEnd ? null : rentFreeStart;
        this.rentFreeEnd = startsAfterEnd ? null : endDate;
    }
}
