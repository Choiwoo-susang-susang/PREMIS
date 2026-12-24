package com.premis.domain.contract.dto;

/*
 * 1223_백종민_결재함 목록에 보여 줄 계약의 건물·호실·임차인을 담는 조회 DTO 추가
 */

import com.premis.domain.contract.entity.ContractChangeType;

public record ContractChangeSummary(
        Long approvalId,
        ContractChangeType changeType,
        String buildingName,
        String unitNo,
        String tenantName) {

    // 예: 강남빌딩 302호 · 가나상사
    public String targetName() {
        return buildingName + " " + unitNo + "호 · " + tenantName;
    }
}