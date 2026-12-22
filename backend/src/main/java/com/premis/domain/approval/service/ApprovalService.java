package com.premis.domain.approval.service;

/*
 * 1221_백종민_결재함 목록과 결재 수신자 후보 조회
 */


import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.premis.domain.approval.dto.ApprovalResponse;
import com.premis.domain.approval.dto.ApproverResponse;
import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.repository.ApprovalRepository;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.common.PageResponse;
import com.premis.global.security.Role;


@Service
@Transactional(readOnly = true)
public class ApprovalService {

    private static final int PAGE_SIZE = 20;
    private final ApprovalRepository approvalRepository;
    private final UserAccountRepository userAccountRepository;

    public ApprovalService(ApprovalRepository approvalRepository, UserAccountRepository userAccountRepository){
        this.approvalRepository = approvalRepository;
        this.userAccountRepository = userAccountRepository;
    }

    // box -> received 내가 수신자 / sent 내가 올림 / 없으면 전체
    public PageResponse<ApprovalResponse> getApprovals(Jwt jwt, ApprovalStatus status, ApprovalType type, String box, int page){
        if(page <0){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "page는 0부터 시작합니다.");
        }
        Long assigneeId = null;
        Long requesterId = null;
        if(box != null){
            switch (box) {
                case "received" -> assigneeId = currentUserId(jwt);
                case "sent" -> requesterId = currentUserId(jwt);
                default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "box는 received 또는 sent입니다.");
            }
        }

        Page<Approval> found = approvalRepository.search(status, type, assigneeId, requesterId, PageRequest.of(page, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id")));

        Map<Long,String> names = userNames(found.getContent()); return PageResponse.of(found.map(approval -> ApprovalResponse.of(approval, names)));
    }

    // 결재를 받을수 있는 사람 = 사용중인 경영진
    public List<ApproverResponse> getApprovers() {
        return userAccountRepository.findByRoleAndActiveTrueOrderByNameAsc(Role.EXECUTIVE.name()).stream().map(user -> new ApproverResponse(user.getId(), user.getName())).toList();
    }

    // 토큰의 sub로 user_account.id를 찾는다.
    // /api/me 를 한번도 안 부른 사람은 행이 없음
    private Long currentUserId(Jwt jwt) {
        return userAccountRepository.findByKeycloakSub(jwt.getSubject())
                .map(UserAccount::getId).orElseThrow(() -> new AccessDeniedException("user_account에 없는 사용자"));
    }

    // 목록에 나온 상신자·수신자 이름을 한 번에 찾는다
    private Map<Long, String> userNames(List<Approval> approvals) {
        Set<Long> ids = new HashSet<>();
        for (Approval approval : approvals) {
            ids.add(approval.getRequesterId());
            ids.add(approval.getAssigneeId());
        }
        return userAccountRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(UserAccount::getId, UserAccount::getName));
    }

}
