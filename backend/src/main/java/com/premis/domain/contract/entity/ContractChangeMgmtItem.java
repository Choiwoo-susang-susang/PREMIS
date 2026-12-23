package com.premis.domain.contract.entity;

/*
 * 1222_백종민_PM이 결재로 올린 새 관리비를 저장하는 엔티티 추가
 */

import java.math.BigDecimal;
import java.time.OffsetDateTime;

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
@Table(name = "contract_change_mgmt_item", schema = "app")
public class ContractChangeMgmtItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "change_request_id", nullable = false, updatable = false)
    private Long changeRequestId;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(nullable = false, precision = 15, scale = 0)
    private BigDecimal amount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public ContractChangeMgmtItem(Long changeRequestId, Long itemId, BigDecimal amount) {
        this.changeRequestId = changeRequestId;
        this.itemId = itemId;
        this.amount = amount;
        this.createdAt = OffsetDateTime.now();
    }
}
