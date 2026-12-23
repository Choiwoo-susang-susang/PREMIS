package com.premis.domain.contract.entity;

/*
 * 1222_백종민_관리비 항목이 있는지 확인할 때 쓰는 엔티티 추가
 * 1223_백종민_결재 화면에 보여 줄 관리비 항목 이름 추가
 * 1223_김주형_코드, 과세 여부, 사용 여부 추가
 */

import com.premis.global.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "mgmt_fee_item", schema = "app")
public class MgmtFeeItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 50)
    private String name;

    // 부가세 과세 여부. 납부만 대행하는 전기료·수도료는 false
    @Column(name = "is_taxable", nullable = false)
    private boolean taxable;

    // 새 계약에서 고를 수 있는 항목인지 여부. 이관용 '일괄' 항목은 false
    @Column(name = "is_active", nullable = false)
    private boolean active;
}
