package com.premis.domain.approval.service;

/*
 * 1221_백종민_결재함 보기(받은·올린) 조건 변환, 이름 채우기, 수신자 후보 확인
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;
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

@ExtendWith(MockitoExtension.class)
class ApprovalServiceTest {

    @Mock
    private ApprovalRepository approvalRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @InjectMocks
    private ApprovalService approvalService;

    // box=received면 내 user_account.id를 수신자 조건으로 넘긴다
    @Test
    void getApprovals_filtersByAssignee_whenBoxReceived() {
        given(userAccountRepository.findByKeycloakSub("sub-exec")).willReturn(Optional.of(user(7L, "경영진", "EXECUTIVE")));
        given(approvalRepository.search(isNull(), isNull(), eq(7L), isNull(), any(Pageable.class))).willReturn(Page.empty());

        approvalService.getApprovals(token("sub-exec"), null, null, "received", 0);

        verify(approvalRepository).search(isNull(), isNull(), eq(7L), isNull(), any(Pageable.class));
    }

    // box=sent면 내 user_account.id를 상신자 조건으로 넘긴다
    @Test
    void getApprovals_filtersByRequester_whenBoxSent() {
        given(userAccountRepository.findByKeycloakSub("sub-pm")).willReturn(Optional.of(user(2L, "피엠", "PM")));
        given(approvalRepository.search(eq(ApprovalStatus.REJECTED), isNull(), isNull(), eq(2L), any(Pageable.class)))
                .willReturn(Page.empty());

        approvalService.getApprovals(token("sub-pm"), ApprovalStatus.REJECTED, null, "sent", 0);

        verify(approvalRepository).search(eq(ApprovalStatus.REJECTED), isNull(), isNull(), eq(2L), any(Pageable.class));
    }

    // box가 received·sent가 아니면 400
    @Test
    void getApprovals_throws400_whenBoxUnknown() {
        assertThatThrownBy(() -> approvalService.getApprovals(token("sub-pm"), null, null, "mine", 0))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // user_account에 없는 사람이 받은·올린 결재를 보면 403
    @Test
    void getApprovals_throws403_whenUserNotSynced() {
        given(userAccountRepository.findByKeycloakSub("sub-new")).willReturn(Optional.empty());

        assertThatThrownBy(() -> approvalService.getApprovals(token("sub-new"), null, null, "sent", 0))
                .isInstanceOf(AccessDeniedException.class);
    }

    // 목록의 상신자·수신자 ID에 이름을 채워 준다
    @Test
    void getApprovals_fillsUserNames_whenApprovalsFound() {
        Approval approval = Approval.submit(ApprovalType.CONTRACT_CHANGE, 10L, 2L, 7L);
        ReflectionTestUtils.setField(approval, "id", 100L);
        given(approvalRepository.search(isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(approval)));
        given(userAccountRepository.findAllById(anyIterable()))
                .willReturn(List.of(user(2L, "피엠", "PM"), user(7L, "경영진", "EXECUTIVE")));

        PageResponse<ApprovalResponse> result = approvalService.getApprovals(token("sub-pm"), null, null, null, 0);

        assertThat(result.totalElements()).isEqualTo(1);
        ApprovalResponse row = result.content().get(0);
        assertThat(row.approvalId()).isEqualTo(100L);
        assertThat(row.requesterName()).isEqualTo("피엠");
        assertThat(row.assigneeName()).isEqualTo("경영진");
        assertThat(row.status()).isEqualTo(ApprovalStatus.PENDING);
    }

    // 수신자 후보는 사용 중인 경영진만 이름순으로 준다
    @Test
    void getApprovers_returnsExecutives_whenCalled() {
        given(userAccountRepository.findByRoleAndActiveTrueOrderByNameAsc("EXECUTIVE"))
                .willReturn(List.of(user(1L, "김경영", "EXECUTIVE"), user(3L, "박경영", "EXECUTIVE")));

        List<ApproverResponse> result = approvalService.getApprovers();

        assertThat(result).containsExactly(new ApproverResponse(1L, "김경영"), new ApproverResponse(3L, "박경영"));
    }

    private Jwt token(String sub) {
        return Jwt.withTokenValue("sample").header("alg", "RS256").subject(sub).build();
    }

    private UserAccount user(Long id, String name, String role) {
        UserAccount user = UserAccount.create("sub-" + id, "17000" + id, name,
                id + "@premis.example", role, OffsetDateTime.now());
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}