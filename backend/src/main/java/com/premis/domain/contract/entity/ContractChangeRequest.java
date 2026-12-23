package com.premis.domain.contract.entity;



/*
 * 1222_백종민_PM이 결재로 올린 새 계약 조건을 저장하는 엔티티 추가
 * 1223_백종민_어느 기존 조건을 바꾸려는 것인지 확인하는 메서드 추가
 */

import java.math.BigDecimal;
import java.time.LocalDate;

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

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "contract_change_request", schema = "app")
public class ContractChangeRequest extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "approval_id", nullable = false, updatable = false)
    private Long approvalId;

    @Column(name = "contract_id", nullable = false, updatable = false)
    private Long contractId;

    @Enumerated(EnumType.STRING)
    @Column(name = "change_type", nullable = false, length = 10)
    private ContractChangeType changeType;

    @Column(name = "new_start", nullable = false)
    private LocalDate newStart;

    @Column(name = "new_end", nullable = false)
    private LocalDate newEnd;

    @Column(name = "new_rent", nullable = false, precision = 15, scale = 0)
    private BigDecimal newRent;

    @Column(name = "new_rent_free_start")
    private LocalDate newRentFreeStart;

    @Column(name = "new_rent_free_end")
    private LocalDate newRentFreeEnd;

    @Column(name = "created_by", updatable = false)
    private Long createdBy;

    public ContractChangeRequest(Long approvalId, Long contractId, ContractChangeType changeType,
                                 LocalDate newStart, LocalDate newEnd, BigDecimal newRent,
                                 LocalDate newRentFreeStart, LocalDate newRentFreeEnd, Long createdBy) {
        this.approvalId = approvalId;
        this.contractId = contractId;
        this.changeType = changeType;
        this.newStart = newStart;
        this.newEnd = newEnd;
        this.newRent = newRent;
        this.newRentFreeStart = newRentFreeStart;
        this.newRentFreeEnd = newRentFreeEnd;
        this.createdBy = createdBy;
    }


    public boolean isBasedOn(ContractTerm term) {
        return switch (changeType) {
            case NEW -> false;
            case RENEWAL -> term.getEndDate().plusDays(1).equals(newStart);
            case CHANGE -> term.getStartDate().isBefore(newStart) && !term.getEndDate().isBefore(newStart);
            case CORRECTION -> term.getStartDate().equals(newStart) && term.getEndDate().equals(newEnd);
        };
    }
}
