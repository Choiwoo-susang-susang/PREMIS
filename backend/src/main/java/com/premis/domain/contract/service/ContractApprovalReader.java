package com.premis.domain.contract.service;

/*
 * 1223_백종민_결재함과 결재 상세에 보여 줄 계약 정보를 찾아 주는 조회 서비스 추가
 */

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.premis.domain.approval.dto.ApprovalTargetChange;
import com.premis.domain.approval.dto.ApprovalTargetSummary;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalTargetReader;
import com.premis.domain.contract.dto.ContractChangeLog;
import com.premis.domain.contract.dto.ContractChangeSummary;
import com.premis.domain.contract.dto.ContractCondition;
import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.repository.ContractChangeRequestRepository;
import com.premis.global.audit.AuditLogService;

@Component
public class ContractApprovalReader implements ApprovalTargetReader {

    private final ContractChangeRequestRepository changeRequestRepository;
    private final ContractConditionService contractConditionService;
    private final AuditLogService auditLogService;

    public ContractApprovalReader(ContractChangeRequestRepository changeRequestRepository,
                                  ContractConditionService contractConditionService,
                                  AuditLogService auditLogService) {
        this.changeRequestRepository = changeRequestRepository;
        this.contractConditionService = contractConditionService;
        this.auditLogService = auditLogService;
    }

    @Override
    public ApprovalType type() {
        return ApprovalType.CONTRACT_CHANGE;
    }

    @Override
    public Map<Long, ApprovalTargetSummary> findSummaries(Collection<Long> approvalIds) {
        return changeRequestRepository.findSummaries(approvalIds).stream()
                .collect(Collectors.toMap(ContractChangeSummary::approvalId, this::toTargetSummary));
    }

    @Override
    public ApprovalTargetChange findChange(Long approvalId) {
        return changeRequestRepository.findByApprovalId(approvalId)
                .map(this::toTargetChange)
                .orElse(ApprovalTargetChange.EMPTY);
    }

    private ApprovalTargetSummary toTargetSummary(ContractChangeSummary summary) {
        return new ApprovalTargetSummary(summary.changeType().name(), summary.targetName());
    }

    private ApprovalTargetChange toTargetChange(ContractChangeRequest change) {
        return new ApprovalTargetChange(findBefore(change), contractConditionService.toCondition(change));
    }

    // 승인된 결재는 계약이 이미 바뀌었으므로 감사 로그에 남긴 이전 조건을 보여 준다
    private ContractCondition findBefore(ContractChangeRequest change) {
        return auditLogService.findLatestDetail(ContractChangeLog.TARGET_TYPE, change.getId(), ContractChangeLog.class)
                .map(ContractChangeLog::before)
                .orElseGet(() -> findCurrent(change));
    }

    private ContractCondition findCurrent(ContractChangeRequest change) {
        return contractConditionService.findBaseTerm(change)
                .map(contractConditionService::toCondition)
                .orElse(null);
    }
}
