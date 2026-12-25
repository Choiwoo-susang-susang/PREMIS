package com.premis.domain.approval.service;

/*
 * 1221_백종민_결재함 목록과 결재 수신자 후보 조회
 * 1222_백종민_결재 상세 조회, 승인·반려·기각 공통 처리 추가
 * 1223_백종민_목록과 상세에 결재 대상 정보를 붙이는 조회 추가
 * 1225_백종민_승인,반려,기각하면 올린 사람에게 알림 보내기 추가
 */

import java.util.HashMap;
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
import com.premis.domain.approval.dto.ApprovalTargetChange;
import com.premis.domain.approval.dto.ApprovalTargetSummary;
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
    private static final Set<String> BOXES = Set.of("received", "sent");

    private final ApprovalRepository approvalRepository;
    private final ApprovalEventRepository approvalEventRepository;
    private final UserAccountRepository userAccountRepository;
    private final ApprovalNotifier approvalNotifier;
    private final Map<ApprovalType, ApprovalTargetHandler> handlers;
    private final Map<ApprovalType, ApprovalTargetReader> readers;

    // 처리기나 조회기가 아직 하나도 없으면 빈 목록이 들어온다. 같은 종류가 2개면 서버가 켜지지 않는다
    public ApprovalService(ApprovalRepository approvalRepository,
                           ApprovalEventRepository approvalEventRepository,
                           UserAccountRepository userAccountRepository,
                           ApprovalNotifier approvalNotifier,
                           List<ApprovalTargetHandler> handlers,
                           List<ApprovalTargetReader> readers) {
        this.approvalRepository = approvalRepository;
        this.approvalEventRepository = approvalEventRepository;
        this.userAccountRepository = userAccountRepository;
        this.approvalNotifier = approvalNotifier;
        this.handlers = handlers.stream()
                .collect(Collectors.toMap(ApprovalTargetHandler::type, Function.identity()));
        this.readers = readers.stream()
                .collect(Collectors.toMap(ApprovalTargetReader::type, Function.identity()));
    }

    // box: received 내가 수신자 · sent 내가 올림 · 없으면 전체
    public PageResponse<ApprovalResponse> getApprovals(Jwt jwt, ApprovalStatus status, ApprovalType type,
                                                       String box, int page) {
        checkSearch(box, page);
        Long assigneeId = "received".equals(box) ? currentUserId(jwt) : null;
        Long requesterId = "sent".equals(box) ? currentUserId(jwt) : null;
        return toList(approvalRepository.search(status, type, assigneeId, requesterId, newestFirst(page)));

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
        return notifyResult(approval);
    }

    @Transactional
    public ApprovalDetailResponse reject(Jwt jwt, Long approvalId, String reason) {
        Long actorId = currentUserId(jwt);
        Approval approval = findForDecision(approvalId);
        approval.reject(actorId, reason.trim());
        saveEvent(approval, actorId, ApprovalAction.REJECT, reason);
        applyToTarget(approval, handler -> handler.onRejected(approval));
        return notifyResult(approval);
    }

    @Transactional
    public ApprovalDetailResponse dismiss(Jwt jwt, Long approvalId, String reason) {
        Long actorId = currentUserId(jwt);
        Approval approval = findForDecision(approvalId);
        approval.dismiss(actorId, reason.trim());
        saveEvent(approval, actorId, ApprovalAction.DISMISS, reason);
        applyToTarget(approval, handler -> handler.onDismissed(approval));
        return notifyResult(approval);
    }


    private void checkSearch(String box, int page) {
        if (page < 0 || (box != null && !BOXES.contains(box))) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
    }

    private PageRequest newestFirst(int page) {
        return PageRequest.of(page, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id"));
    }

    // 이름과 대상 정보는 한 쪽에 나올 결재를 모아 한 번에 찾는다
    private PageResponse<ApprovalResponse> toList(Page<Approval> found) {
        Map<Long, String> names = userNames(participantIds(found.getContent()));
        Map<Long, ApprovalTargetSummary> targets = findTargets(found.getContent());
        return PageResponse.of(found.map(approval -> ApprovalResponse.of(approval, names,
                targets.getOrDefault(approval.getId(), ApprovalTargetSummary.EMPTY))));
    }

    private ApprovalDetailResponse toDetail(Approval approval) {
        List<ApprovalEvent> events = approvalEventRepository.findByApprovalIdOrderByIdAsc(approval.getId());
        Set<Long> userIds = participantIds(List.of(approval));
        events.forEach(event -> userIds.add(event.getActorId()));
        ApprovalTargetSummary target = findTargets(List.of(approval))
                .getOrDefault(approval.getId(), ApprovalTargetSummary.EMPTY);
        return ApprovalDetailResponse.of(approval, events, userNames(userIds), target, findChange(approval));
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

    // 결재를 종류별로 나눠 그 종류의 조회기에 맡긴다. 조회기가 없는 종류는 빠진다
    private Map<Long, ApprovalTargetSummary> findTargets(List<Approval> approvals) {
        Map<Long, ApprovalTargetSummary> targets = new HashMap<>();
        approvals.stream()
                .filter(approval -> readers.containsKey(approval.getType()))
                .collect(Collectors.groupingBy(Approval::getType,
                        Collectors.mapping(Approval::getId, Collectors.toList())))
                .forEach((type, ids) -> targets.putAll(readers.get(type).findSummaries(ids)));
        return targets;
    }

    // 올린 사람에게 처리 결과를 알리고, 화면에 돌려줄 상세를 만든다
    private ApprovalDetailResponse notifyResult(Approval approval) {
        ApprovalDetailResponse detail = toDetail(approval);
        approvalNotifier.notifyDecided(approval, detail.targetName());
        return detail;
    }

    private ApprovalTargetChange findChange(Approval approval) {
        ApprovalTargetReader reader = readers.get(approval.getType());
        return reader == null ? ApprovalTargetChange.EMPTY : reader.findChange(approval.getId());
    }

    // 토큰의 sub로 user_account.id를 찾는다 (/api/me를 한 번도 안 부른 사람은 행이 없다)
    private Long currentUserId(Jwt jwt) {
        return userAccountRepository.findByKeycloakSub(jwt.getSubject())
                .map(UserAccount::getId)
                .orElseThrow(() -> new AccessDeniedException("user_account에 없는 사용자"));
    }


    // 상신자와 수신자의 번호를 모은다
    private Set<Long> participantIds(List<Approval> approvals) {
        Set<Long> userIds = new HashSet<>();
        approvals.forEach(approval -> {
            userIds.add(approval.getRequesterId());
            userIds.add(approval.getAssigneeId());
        });
        return userIds;
    }

    // 화면에 나올 사람들의 이름을 한 번에 찾는다
    private Map<Long, String> userNames(Set<Long> userIds) {
        return userAccountRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, UserAccount::getName));
    }
}