package com.premis.domain.approval.service;

/*
 * 1223_백종민_계약·마스터리스·보고서 결재를 올리는 공통 서비스 추가
 * 1224_백종민_반려된 결재를 찾아 다시올리는 기능 추가
 * 1225_백종민_결재를 올리면 수신자에게 알림 보내기 추가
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
    private final ApprovalNotifier approvalNotifier;


    public ApprovalSubmitService(ApprovalRepository approvalRepository, ApprovalEventRepository approvalEventRepository, UserAccountRepository userAccountRepository, ApprovalNotifier approvalNotifier){
        this.approvalRepository = approvalRepository;
        this.approvalEventRepository = approvalEventRepository;
        this.userAccountRepository = userAccountRepository;
        this.approvalNotifier = approvalNotifier;


    }

    // 부르는 쪽의 트랜잭션에 함께 묶인다. 상신 내용 저장이 실패하면 결재도 남지 않는다.
    @Transactional
    public Approval submit(Jwt jwt, ApprovalType type, Long targetId, Long assigneeId) {
        Long requesterId = currentUserId(jwt);
        checkAssignee(assigneeId);
        checkNoPending(type, targetId);
        return save(Approval.submit(type, targetId, requesterId, assigneeId), ApprovalAction.SUBMIT);
    }

    // 다시 올릴 수 있는 결재만 돌려준다. 잠그고 읽어서 같은 결재를 동시에 두 번 다시 올릴 수 없다
    @Transactional
    public Approval findResubmittable(Jwt jwt, Long approvalId) {
        Approval approval = findForUpdate(approvalId);
        approval.checkResubmittable(currentUserId(jwt));
        checkNotResubmitted(approvalId);
        return approval;
    }

    // findResubmittable로 찾은 결재만 넘긴다
    @Transactional
    public Approval resubmit(Approval rejected, Long assigneeId) {
        checkAssignee(assigneeId);
        checkNoPending(rejected.getType(), rejected.getTargetId());
        return save(Approval.resubmit(rejected, assigneeId), ApprovalAction.RESUBMIT);
    }

    // 토큰의 sub로 user_account.id를 찾는다
    private Long currentUserId(Jwt jwt) {
        return userAccountRepository.findByKeycloakSub(jwt.getSubject())
                .map(UserAccount::getId)
                .orElseThrow(() -> new AccessDeniedException("user_account에 없는 사용자"));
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

    private void checkNoPending(ApprovalType type, Long targetId){
        if(hasPending(type, targetId)) {
            throw new BusinessException(ErrorCode.APPROVAL_IN_PROGRESS);
        }
    }
    private boolean hasPending(ApprovalType type, Long targetId) {
        return switch (type) {
            case CONTRACT_CHANGE -> approvalRepository.existsByContractIdAndStatus(targetId, ApprovalStatus.PENDING);
            case MASTER_LEASE -> approvalRepository.existsByMasterLeaseIdAndStatus(targetId, ApprovalStatus.PENDING);
            case REPORT -> approvalRepository.existsByReportIdAndStatus(targetId, ApprovalStatus.PENDING);
        };
    }
    // 결재와 함께 누가 올렸는지 이력을 남기고 수신자에게 알림
    private Approval save(Approval approval, ApprovalAction action) {
        Approval saved = approvalRepository.save(approval);
        approvalEventRepository.save(ApprovalEvent.of(saved.getId(), saved.getRequesterId(), action, null));
        approvalNotifier.notifyRequested(saved);
        return saved;
    }

    private Approval findForUpdate(Long approvalId) {
        return approvalRepository.findByIdForUpdate(approvalId)
                .orElseThrow(() -> new BusinessException(ErrorCode.APPROVAL_NOT_FOUND));
    }

    // 반려된 결재 1건은 한 번만 다시 올릴 수 있다. 또 반려되면 새로 올린 결재를 다시 올린다
    private void checkNotResubmitted(Long approvalId) {
        if (approvalRepository.existsByPrevApprovalId(approvalId)) {
            throw new BusinessException(ErrorCode.APPROVAL_ALREADY_RESUBMITTED);
        }
    }
}
