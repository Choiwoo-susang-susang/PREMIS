package com.premis.domain.contract.entity;
/*
 * 1222_백종민_관리비 항목이 있는지 확인할 때 쓰는 엔티티 추가
 * 1223_백종민_결재 화면에 보여 줄 관리비 항목 이름 추가
 */

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import jakarta.persistence.Column;

// 코드, 과세 여부 등 나머지 컬럼은 계약등록에서 추가함
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "mgmt_fee_item", schema = "app")
public class MgmtFeeItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String name;

}
