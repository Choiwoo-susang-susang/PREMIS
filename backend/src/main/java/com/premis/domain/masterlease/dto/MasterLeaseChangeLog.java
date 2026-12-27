package com.premis.domain.masterlease.dto;

/*
 * 1227_백종민_마스터리스 결재를 처리할 때 감사 로그에 남길 기존 조건과 올린 조건을 담는 DTO 추가
 */

import java.util.List;

import com.premis.domain.masterlease.entity.MasterLease;

// before: 이미 승인돼 있던 마스터리스. 없으면 null · after: 결재로 올린 조건
public record MasterLeaseChangeLog(Long beforeId, MasterLeaseCondition before, MasterLeaseCondition after) {

    // 감사 로그의 대상 종류. 재상신하면 같은 마스터리스를 고쳐 쓰므로, 대상 번호는 결재 번호로 남긴다
    public static final String TARGET_TYPE = "MASTER_LEASE_APPROVAL";

    public static MasterLeaseChangeLog of(MasterLease lease, List<MasterLease> overlaps) {
        MasterLeaseCondition after = MasterLeaseCondition.of(lease);
        if (overlaps.isEmpty()) {
            return new MasterLeaseChangeLog(null, null, after);
        }
        MasterLease before = overlaps.getFirst();
        return new MasterLeaseChangeLog(before.getId(), MasterLeaseCondition.of(before), after);
    }
}