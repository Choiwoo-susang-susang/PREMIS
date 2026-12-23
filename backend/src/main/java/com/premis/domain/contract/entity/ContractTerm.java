package com.premis.domain.contract.entity;

/*
 * 1217_김주형_계약 조건 엔티티 생성 (호실 임대 여부 확인용 기간만)
 * 1222_김주형_계약 번호와 조회 메서드 추가
 * 1223_백종민_임대료와 렌트프리, 승인된 조건을 만들고 고치는 메서드 추가
 */

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

// 임대료, 렌트프리 등 나머지 컬럼은 계약 등록(F-14)에서 추가한다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "contract_term", schema = "app")
public class ContractTerm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_id", nullable = false)
    private Long contractId;

    @Column(name = "unit_id", nullable = false)
    private Long unitId;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false, precision = 15, scale = 0)
    private BigDecimal rent;

    @Column(name = "rent_free_start")
    private LocalDate rentFreeStart;

    @Column(name = "rent_free_end")
    private LocalDate rentFreeEnd;

    // 이 조건을 만든 결재 내용의 번호. 이관된 계약은 비어 있다
    @Column(name = "change_request_id", updatable = false)
    private Long changeRequestId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "created_by", updatable = false)
    private Long createdBy;

    // 승인된 결재 내용으로 새 조건을 만든다
    public static ContractTerm from(ContractChangeRequest change, Long unitId) {
        ContractTerm term = new ContractTerm();
        term.contractId = change.getContractId();
        term.unitId = unitId;
        term.startDate = change.getNewStart();
        term.endDate = change.getNewEnd();
        term.changeRequestId = change.getId();
        term.createdAt = OffsetDateTime.now();
        term.createdBy = change.getCreatedBy();
        term.applyRent(change);
        return term;
    }

    // 정정: 기간은 그대로 두고 임대료와 렌트프리만 고침
    public void correct(ContractChangeRequest change) {
        applyRent(change);
    }

    // 변경
    public void endBefore(LocalDate nextStart) {
        this.endDate = nextStart.minusDays(1);
        cutRentFree();
    }

    private void applyRent(ContractChangeRequest change) {
        this.rent = change.getNewRent();
        this.rentFreeStart = change.getNewRentFreeStart();
        this.rentFreeEnd = change.getNewRentFreeEnd();
    }

    // 렌트프리는 조건 기간 안에 있어야 하므로 줄어든 종료일에 맞춘다
    private void cutRentFree() {
        if (rentFreeEnd == null || !rentFreeEnd.isAfter(endDate)) {
            return;
        }
        boolean startsAfterEnd = rentFreeStart.isAfter(endDate);
        this.rentFreeStart = startsAfterEnd ? null : rentFreeStart;
        this.rentFreeEnd = startsAfterEnd ? null : endDate;
    }
}
