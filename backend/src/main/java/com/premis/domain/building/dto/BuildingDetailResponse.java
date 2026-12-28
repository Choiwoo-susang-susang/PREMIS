package com.premis.domain.building.dto;

/*
 * 1217_김주형_건물 상세 응답 생성
 * 1228_김주형_현재 마스터리스 요약과 승인 대기·반려 상태 추가
 */

import com.premis.domain.approval.entity.ApprovalStatus;

import java.math.BigDecimal;

// 층 범위, 면적, 호실 수는 사용 중인 호실로 계산한다. 호실이 없으면 층 범위는 null이다
// 오늘 유효한 마스터리스가 없으면 masterLease가, 승인 대기나 반려된 것이 없으면 masterLeasePendingStatus가 null이다
public record BuildingDetailResponse(
    Long id,
    Long ownerId,
    String ownerName,
    String name,
    String address,
    String district,
    boolean isActive,
    Integer floorMin,
    Integer floorMax,
    BigDecimal totalArea,
    int unitCount,
    int vacantCount,
    CurrentMasterLease masterLease,
    ApprovalStatus masterLeasePendingStatus
) {
}
