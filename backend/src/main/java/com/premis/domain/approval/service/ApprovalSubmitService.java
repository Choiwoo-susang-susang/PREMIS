package com.premis.domain.approval.service;

/*
 * 1223_백종민_계약·마스터리스·보고서 결재를 올리는 공통 서비스 추가
 */

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalAction;
import com.premis.domain.approval.entity.ApprovalEvent;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.repository.ApprovalEventRepository;
import com.premis.domain.approval.repository.ApprovalRepository;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.Role;

@Service
public class ApprovalSubmitService {

    private final ApprovalRepository approvalRepository;
    private final ApprovalEventRepository approvalEventRepository;
    private final UserAccountRepository userAccountRepository;

    public ApprovalSubmitService(ApprovalRepository approvalRepository, ApprovalEventRepository approvalEventRepository, UserAccountRepository userAccountRepository){
        this.approvalRepository = approvalRepository;
        this.approvalEventRepository = approvalEventRepository;
        this.userAccountRepository = userAccountRepository;

    }

    // 부르는 쪽의 트랜잭션에 함께 묶인다. 상신 내용 저장이 실패하면 결재도 남지 않는다.
    @Transactional
    public Approval submit(Jwt jwt, ApprovalType type, Long targetId, Long assigneeId) {
        Long requesterId = userAccountRepository.findByKeycloakSub(jwt.getSubject())
                .map(UserAccount::getId)
                .orElseThrow(() -> new AccessDeniedException("user_account에 없는 사용자"));

        checkAssignee(assigneeId);
        if (hasPending(type, targetId)) {
            throw new BusinessException(ErrorCode.APPROVAL_IN_PROGRESS);
        }

        Approval approval = approvalRepository.save(Approval.submit(type, targetId, requesterId, assigneeId));
        approvalEventRepository.save(ApprovalEvent.of(approval.getId(), requesterId, ApprovalAction.SUBMIT, null));
        return approval;
    }

    // 수신자는 사용 중인 경영진이어야한다.
    private void checkAssignee(Long assigneeId){
        boolean executive = userAccountRepository.findById(assigneeId)
                .filter(UserAccount::isActive)
                .filter(user -> Role.EXECUTIVE.name().equals(user.getRole()))
                .isPresent();
        if(!executive) {
            throw new BusinessException(ErrorCode.INVALID_ASSIGNEE);
        }
    }

    private boolean hasPending(ApprovalType type, Long targetId) {
        return switch (type) {
            case CONTRACT_CHANGE -> approvalRepository.existsByContractIdAndStatus(targetId, ApprovalStatus.PENDING);
            case MASTER_LEASE -> approvalRepository.existsByMasterLeaseIdAndStatus(targetId, ApprovalStatus.PENDING);
            case REPORT -> approvalRepository.existsByReportIdAndStatus(targetId, ApprovalStatus.PENDING);
        };
    }
}
