package com.premis.domain.contract.entity;

/*
 * 1222_김주형_계약 엔티티 생성 (호실 승인 대기 확인용)
 * 1223_백종민_결재 결과에 맞춰 계약의 승인 상태를 바꾸는 메서드 추가
 */

import com.premis.domain.approval.entity.ApprovalStatus;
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

// 보증금, 가상계좌 등 나머지 컬럼은 계약 등록(F-14)에서 추가한다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "contract", schema = "app")
public class Contract {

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

    public void changeApprovalStatus(ApprovalStatus approvalStatus) {
        this.approvalStatus = approvalStatus;
    }
}
