package com.premis.domain.approval.service;

/*
 * 1221_백종민_결재함 목록과 결재 수신자 후보 조회
 * 1222_백종민_결재 상세 조회, 승인·반려·기각 공통 처리 추가
 */

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.premis.domain.approval.dto.ApprovalDetailResponse;
import com.premis.domain.approval.dto.ApprovalResponse;
import com.premis.domain.approval.dto.ApproverResponse;
import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalAction;
import com.premis.domain.approval.entity.ApprovalEvent;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.repository.ApprovalEventRepository;
import com.premis.domain.approval.repository.ApprovalRepository;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.common.PageResponse;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.Role;

@Service
@Transactional(readOnly = true)
public class ApprovalService {

    private static final Logger log = LoggerFactory.getLogger(ApprovalService.class);
    private static final int PAGE_SIZE = 20;

    private final ApprovalRepository approvalRepository;
    private final ApprovalEventRepository approvalEventRepository;
    private final UserAccountRepository userAccountRepository;
    private final Map<ApprovalType, ApprovalTargetHandler> handlers;

    // 처리기가 아직 하나도 없으면 빈 목록이 들어온다. 같은 종류가 2개면 서버가 켜지지 않는다
    public ApprovalService(ApprovalRepository approvalRepository,
                           ApprovalEventRepository approvalEventRepository,
                           UserAccountRepository userAccountRepository,
                           List<ApprovalTargetHandler> handlers) {
        this.approvalRepository = approvalRepository;
        this.approvalEventRepository = approvalEventRepository;
        this.userAccountRepository = userAccountRepository;
        this.handlers = handlers.stream()
                .collect(Collectors.toMap(ApprovalTargetHandler::type, Function.identity()));
    }

    // box: received 내가 수신자 · sent 내가 올림 · 없으면 전체
    public PageResponse<ApprovalResponse> getApprovals(Jwt jwt, ApprovalStatus status, ApprovalType type,
                                                       String box, int page) {
        if (page < 0) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        Long assigneeId = null;
        Long requesterId = null;
        if (box != null) {
            switch (box) {
                case "received" -> assigneeId = currentUserId(jwt);
                case "sent" -> requesterId = currentUserId(jwt);
                default -> throw new BusinessException(ErrorCode.INVALID_INPUT);
            }
        }

        Page<Approval> found = approvalRepository.search(status, type, assigneeId, requesterId,
                PageRequest.of(page, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id")));

        Set<Long> userIds = new HashSet<>();
        for (Approval approval : found) {
            userIds.add(approval.getRequesterId());
            userIds.add(approval.getAssigneeId());
        }
        Map<Long, String> names = userNames(userIds);
        return PageResponse.of(found.map(approval -> ApprovalResponse.of(approval, names)));
    }

    // 결재를 받을 수 있는 사람 = 사용 중인 경영진
    public List<ApproverResponse> getApprovers() {
        return userAccountRepository.findByRoleAndActiveTrueOrderByNameAsc(Role.EXECUTIVE.name()).stream()
                .map(user -> new ApproverResponse(user.getId(), user.getName()))
                .toList();
    }

    public ApprovalDetailResponse getApproval(Long approvalId) {
        return toDetail(approvalRepository.findById(approvalId)
                .orElseThrow(() -> new BusinessException(ErrorCode.APPROVAL_NOT_FOUND)));
    }

    @Transactional
    public ApprovalDetailResponse approve(Jwt jwt, Long approvalId, String comment) {
        Long actorId = currentUserId(jwt);
        Approval approval = findForDecision(approvalId);
        approval.approve(actorId);
        saveEvent(approval, actorId, ApprovalAction.APPROVE, comment);
        applyToTarget(approval, handler -> handler.onApproved(approval));
        return toDetail(approval);
    }

    @Transactional
    public ApprovalDetailResponse reject(Jwt jwt, Long approvalId, String reason) {
        Long actorId = currentUserId(jwt);
        Approval approval = findForDecision(approvalId);
        approval.reject(actorId, reason.trim());
        saveEvent(approval, actorId, ApprovalAction.REJECT, reason);
        applyToTarget(approval, handler -> handler.onRejected(approval));
        return toDetail(approval);
    }

    @Transactional
    public ApprovalDetailResponse dismiss(Jwt jwt, Long approvalId, String reason) {
        Long actorId = currentUserId(jwt);
        Approval approval = findForDecision(approvalId);
        approval.dismiss(actorId, reason.trim());
        saveEvent(approval, actorId, ApprovalAction.DISMISS, reason);
        applyToTarget(approval, handler -> handler.onDismissed(approval));
        return toDetail(approval);
    }

    // 처리하는 동안 같은 결재를 다른 요청이 처리하지 못하게 행을 잠그고 읽는다
    private Approval findForDecision(Long approvalId) {
        return approvalRepository.findByIdForUpdate(approvalId)
                .orElseThrow(() -> new BusinessException(ErrorCode.APPROVAL_NOT_FOUND));
    }

    private void saveEvent(Approval approval, Long actorId, ApprovalAction action, String comment) {
        String text = comment == null || comment.isBlank() ? null : comment.trim();
        approvalEventRepository.save(ApprovalEvent.of(approval.getId(), actorId, action, text));
    }

    // 결재 종류에 맞는 처리기에 대상 반영을 맡긴다
    private void applyToTarget(Approval approval, Consumer<ApprovalTargetHandler> work) {
        ApprovalTargetHandler handler = handlers.get(approval.getType());
        if (handler == null) {
            log.warn("결재 {}: {} 처리기가 없어 결재 상태만 바꿨습니다.", approval.getId(), approval.getType());
            return;
        }
        work.accept(handler);
    }

    private ApprovalDetailResponse toDetail(Approval approval) {
        List<ApprovalEvent> events = approvalEventRepository.findByApprovalIdOrderByIdAsc(approval.getId());
        Set<Long> userIds = new HashSet<>();
        userIds.add(approval.getRequesterId());
        userIds.add(approval.getAssigneeId());
        events.forEach(event -> userIds.add(event.getActorId()));
        return ApprovalDetailResponse.of(approval, events, userNames(userIds));
    }

    // 토큰의 sub로 user_account.id를 찾는다 (/api/me를 한 번도 안 부른 사람은 행이 없다)
    private Long currentUserId(Jwt jwt) {
        return userAccountRepository.findByKeycloakSub(jwt.getSubject())
                .map(UserAccount::getId)
                .orElseThrow(() -> new AccessDeniedException("user_account에 없는 사용자"));
    }

    // 화면에 나올 사람들의 이름을 한 번에 찾는다
    private Map<Long, String> userNames(Set<Long> userIds) {
        return userAccountRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, UserAccount::getName));
    }
}