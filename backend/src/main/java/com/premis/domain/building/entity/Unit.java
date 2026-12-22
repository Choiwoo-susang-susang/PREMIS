package com.premis.domain.building.entity;

/*
 * 1217_김주형_호실 엔티티 생성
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

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public Unit(Building building, String unitNo, int floor, BigDecimal area) {
        this.building = building;
        update(unitNo, floor, area);
    }

    public final void update(String unitNo, int floor, BigDecimal area) {
        this.unitNo = unitNo;
        this.floor = floor;
        this.area = area;
    }

    public void changeActive(boolean active) {
        this.active = active;
    }
}
