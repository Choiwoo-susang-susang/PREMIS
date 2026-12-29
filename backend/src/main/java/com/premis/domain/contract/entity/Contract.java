package com.premis.domain.contract.entity;

/*
 * 1222_김주형_계약 엔티티 생성 (호실 승인 대기 확인용)
 * 1223_백종민_결재 결과에 맞춰 계약의 승인 상태를 바꾸는 메서드 추가
 * 1223_김주형_계약 등록에 필요한 나머지 컬럼과 생성자 추가
 * 1224_백종민_승인된 계약에 가상계좌번호를 한번만 넣는 메서드 추가
 * 1229_백종민_반려된 신규 계약의 보증금을 고치고 승인 대기로 되돌리는 메서드 추가
 */

import com.premis.domain.approval.entity.ApprovalStatus;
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

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "contract", schema = "app")
public class Contract extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "unit_id", nullable = false)
    private Long unitId;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    // PENDING 승인 대기, APPROVED 승인, REJECTED 반려, DISMISSED 기각
    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 10)
    private ApprovalStatus approvalStatus;

    @Column(nullable = false, precision = 15, scale = 0)
    private BigDecimal deposit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ContractSource source;

    @Column(name = "contract_file_path", length = 500)
    private String contractFilePath;

    @Enumerated(EnumType.STRING)
    @Column(name = "renewal_status", nullable = false, length = 10)
    private ContractRenewalStatus renewalStatus;

    // 승인될 때 배정된다. 승인 전에는 비어 있다
    @Column(name = "virtual_account_no", length = 20)
    private String virtualAccountNo;

    @Column(name = "created_by", updatable = false)
    private Long createdBy;

    // 화면에서 등록한 계약은 승인 대기로 시작한다
    public Contract(Long unitId, Long tenantId, BigDecimal deposit, Long createdBy) {
        this.unitId = unitId;
        this.tenantId = tenantId;
        this.deposit = deposit;
        this.createdBy = createdBy;
        this.approvalStatus = ApprovalStatus.PENDING;
        this.source = ContractSource.MANUAL;
        this.renewalStatus = ContractRenewalStatus.NONE;
    }

    public void changeContractFile(String contractFilePath) {
        this.contractFilePath = contractFilePath;
    }

    public void changeApprovalStatus(ApprovalStatus approvalStatus) {
        this.approvalStatus = approvalStatus;
    }


    // 재상신: 보증금을 고치고 승인 대기로 되돌림. 호실과 임차인은 그대로
    public void revise(BigDecimal deposit){
        this.deposit = deposit;
        this.approvalStatus = ApprovalStatus.PENDING;
    }

    // 승인된 계약에 한 번만 넣는다. 넣은 번호는 바꾸지 않는다
    public void assignVirtualAccountNo(String virtualAccountNo) {
        checkAssignable();
        this.virtualAccountNo = virtualAccountNo;
    }

    private void checkAssignable() {
        if (approvalStatus != ApprovalStatus.APPROVED) {
            throw new IllegalStateException("계약 " + id + "번은 승인되지 않아 가상계좌번호를 줄 수 없습니다.");
        }
        if (virtualAccountNo != null) {
            throw new IllegalStateException("계약 " + id + "번은 가상계좌번호가 이미 있습니다.");
        }
    }
}
