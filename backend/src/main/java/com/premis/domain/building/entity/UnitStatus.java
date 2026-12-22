package com.premis.domain.building.entity;

/*
 * 1217_김주형_호실 임대 상태 생성
 * 1222_김주형_승인 대기 상태 추가
 */

public enum UnitStatus {
    LEASED,  // 임대 중
    PENDING_APPROVAL,  // 승인 대기 계약만 있음 (공실 수에는 포함)
    VACANT   // 공실
}
