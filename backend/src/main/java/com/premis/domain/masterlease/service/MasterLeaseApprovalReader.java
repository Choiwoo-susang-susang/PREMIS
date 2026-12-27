package com.premis.domain.masterlease.service;

/*
 * 1227_백종민_결재함과 결재 상세에 보여 줄 마스터리스 정보를 찾아 주는 조회 서비스 추가
 */

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.premis.domain.approval.dto.ApprovalTargetChange;
import com.premis.domain.approval.dto.ApprovalTargetSummary;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalTargetReader;
import com.premis.domain.masterlease.dto.MasterLeaseChangeLog;
import com.premis.domain.masterlease.dto.MasterLeaseSummary;
import com.premis.domain.masterlease.entity.MasterLease;
import com.premis.domain.masterlease.repository.MasterLeaseRepository;
import com.premis.global.audit.AuditLogService;

@Component
public class MasterLeaseApprovalReader implements ApprovalTargetReader {

    private final MasterLeaseRepository masterLeaseRepository;
    private final AuditLogService auditLogService;

    public MasterLeaseApprovalReader(MasterLeaseRepository masterLeaseRepository, AuditLogService auditLogService) {
        this.masterLeaseRepository = masterLeaseRepository;
        this.auditLogService = auditLogService;
    }

    @Override
    public ApprovalType type() {
        return ApprovalType.MASTER_LEASE;
    }

    // 신규·갱신 같은 상신 종류는 계약에만 있어서 비워 둔다
    @Override
    public Map<Long, ApprovalTargetSummary> findSummaries(Collection<Long> approvalIds) {
        return masterLeaseRepository.findSummaries(approvalIds).stream()
                .collect(Collectors.toMap(MasterLeaseSummary::approvalId,
                        summary -> new ApprovalTargetSummary(null, summary.buildingName())));
    }

    // 처리한 결재는 그때 남긴 기록을, 대기 중인 결재는 지금 조건을 보여 준다
    @Override
    public ApprovalTargetChange findChange(Long approvalId) {
        return auditLogService.findLatestDetail(MasterLeaseChangeLog.TARGET_TYPE, approvalId, MasterLeaseChangeLog.class)
                .or(() -> masterLeaseRepository.findByApprovalId(approvalId).map(this::toCurrentChange))
                .map(change -> new ApprovalTargetChange(change.before(), change.after()))
                .orElse(ApprovalTargetChange.EMPTY);
    }

    private MasterLeaseChangeLog toCurrentChange(MasterLease lease) {
        return MasterLeaseChangeLog.of(lease, masterLeaseRepository.findApprovedOverlaps(lease));
    }
}