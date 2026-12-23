package com.premis.domain.building.entity;

/*
 * 1217_김주형_소유주 엔티티 생성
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

// 연락처·계좌(phone_enc, account_enc)는 암호화 기능이 생기면 추가한다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "owner", schema = "app")
public class Owner extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "biz_no", nullable = false, length = 12)
    private String bizNo;

    @Column(length = 50)
    private String representative;

    private String address;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
