package com.premis.domain.building.entity;

/*
 * 1217_김주형_건물 엔티티 생성
 */

import com.premis.global.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

// 관리 계좌(mgmt_account_enc)는 암호화 기능이 생기면 추가한다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "building", schema = "app")
public class Building extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private Owner owner;

    @Column(nullable = false, length = 100)
    private String name;

    private String address;

    @Column(length = 20)
    private String district;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public Building(Owner owner, String name, String address, String district) {
        update(owner, name, address, district);
    }

    public final void update(Owner owner, String name, String address, String district) {
        this.owner = owner;
        this.name = name;
        this.address = address;
        this.district = district;
    }

    public void changeActive(boolean active) {
        this.active = active;
    }
}
