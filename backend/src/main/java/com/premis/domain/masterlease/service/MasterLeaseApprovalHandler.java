package com.premis.domain.masterlease.service;

/*
 * 1227_백종민_마스터리스 결재의 승인·반려·기각 결과를 마스터리스에 반영하는 서비스 추가
 */

import java.util.List;

import org.springframework.stereotype.Component;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalTargetHandler;
import com.premis.domain.masterlease.dto.MasterLeaseChangeLog;
import com.premis.domain.masterlease.entity.MasterLease;
import com.premis.domain.masterlease.repository.MasterLeaseRepository;
import com.premis.global.audit.AuditLogService;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;



// 1. checkOverlap: 등록할 때 했던 겹침 검사를 다시 한다. 결재를 기다리는 동안 기존 계약이 바뀌었을 수 있다.
// 2. saveLog: 값을 바꾸기 전에 감사 로그를 남긴다. 순서가 바뀌면 줄어든 종료일이 원안으로 남는다.
// 3. endCurrent: 기존 것을 새 시작일 전날로 끝내고 flush한다. 이걸 빼면 새 것이 먼저 승인으로 저장되면서 DB의 기간 겹침 금지(ex_master_lease_building_period)에 걸릴 수 있다.
// 4. 상태를 승인으로 바꾼다.

@Component
public class MasterLeaseApprovalHandler implements ApprovalTargetHandler {

    private final MasterLeaseRepository masterLeaseRepository;
    private final AuditLogService auditLogService;

    public MasterLeaseApprovalHandler(MasterLeaseRepository masterLeaseRepository, AuditLogService auditLogService) {
        this.masterLeaseRepository = masterLeaseRepository;
        this.auditLogService = auditLogService;
    }

    @Override
    public ApprovalType type() {
        return ApprovalType.MASTER_LEASE;
    }

    @Override
    public void onApproved(Approval approval) {
        MasterLease lease = findLease(approval);
        List<MasterLease> overlaps = masterLeaseRepository.findApprovedOverlaps(lease);
        checkOverlap(lease, overlaps);
        saveLog(approval, lease, overlaps);
        endCurrent(lease, overlaps);
        lease.changeApprovalStatus(approval.getStatus());
    }

    @Override
    public void onDismissed(Approval approval){
        close(approval);
    }

    @Override
    public void onRejected(Approval approval){
        close(approval);
    }

    // 반려, 기각 : 올린 마스터리스만 닫는다. 이미 승인된 마스터리스는 그대로
    private void close(Approval approval){
        MasterLease lease = findLease(approval);
        saveLog(approval, lease, masterLeaseRepository.findApprovedOverlaps(lease));
        lease.changeApprovalStatus(approval.getStatus());
    }

    private MasterLease findLease(Approval approval) {
        return masterLeaseRepository.findById(approval.getMasterLeaseId())
                .orElseThrow(() -> new IllegalStateException("결재 " + approval.getId() + "번에 올린 마스터리스가 없습니다."));
    }

    // 등록할 때 본 조겅늘 승인 할 때 다시 본다. 겹치는 것은 먼저 시작한 1개까지만 됨
    private void checkOverlap(MasterLease lease, List<MasterLease> overlaps){
        boolean startsFirst = overlaps.stream().allMatch(current -> current.getStartDate().isBefore(lease.getStartDate()));
        if(overlaps.size() > 1 || !startsFirst){
            throw new BusinessException(ErrorCode.MASTER_LEASE_OVERLAP);
        }

    }

    // 값을 바꾸기 전에 남긴다. 기간을 줄이거나 재상신으로 고치면 이전 값을 알 수 없다
    private void saveLog(Approval approval, MasterLease lease, List<MasterLease> overlaps) {
        auditLogService.save(approval.getApproverId(), "MASTER_LEASE_" + approval.getStatus(),
                MasterLeaseChangeLog.TARGET_TYPE, approval.getId(), MasterLeaseChangeLog.of(lease, overlaps));
    }

    // 기간 중 변경이면 기존 마스터리스를 새 시작일 전날로 끝낸다
    private void endCurrent(MasterLease lease, List<MasterLease> overlaps) {
        overlaps.forEach(current -> current.endBefore(lease.getStartDate()));
        // 줄인 종료일을 DB에 먼저 보낸다. 새 것이 먼저 승인되면 DB의 기간 겹침 금지에 걸린다
        masterLeaseRepository.flush();
    }
}
