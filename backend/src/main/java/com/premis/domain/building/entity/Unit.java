package com.premis.domain.building.entity;

/*
 * 1217_김주형_호실 엔티티 생성
 * 1222_김주형_목표 임대료 추가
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

import java.math.BigDecimal;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "unit", schema = "app")
public class Unit extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "building_id", nullable = false, updatable = false)
    private Building building;

    @Column(name = "unit_no", nullable = false, length = 20)
    private String unitNo;

    // 지하는 -1, -2로 저장하고 0층은 없다
    @Column(nullable = false)
    private int floor;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal area;

    // 호실을 채울 때 받으려는 월 금액(원, 공급가액). 0이면 목표 미입력
    @Column(name = "target_rent", nullable = false, precision = 15, scale = 0)
    private BigDecimal targetRent = BigDecimal.ZERO;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public Unit(Building building, String unitNo, int floor, BigDecimal area, BigDecimal targetRent) {
        this.building = building;
        update(unitNo, floor, area, targetRent);
    }

    public final void update(String unitNo, int floor, BigDecimal area, BigDecimal targetRent) {
        this.unitNo = unitNo;
        this.floor = floor;
        this.area = area;
        this.targetRent = targetRent;
    }

    public void changeActive(boolean active) {
        this.active = active;
    }
}
