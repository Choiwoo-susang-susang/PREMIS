package com.premis.domain.approval.service;

/*
 * 1223_백종민_결재 올리기 공통 서비스 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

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

@ExtendWith(MockitoExtension.class)
class ApprovalSubmitServiceTest {

    private static final long CONTRACT = 10L;
    private static final long PM = 2L;
    private static final long EXECUTIVE = 7L;

    @Mock
    private ApprovalRepository approvalRepository;

    @Mock
    private ApprovalEventRepository approvalEventRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @InjectMocks
    private ApprovalSubmitService approvalSubmitService;

    // 상신하면 대기 결재와 SUBMIT 이력이 남고, 상신자는 토큰의 사용자다
    @Test
    void submit_savesApprovalAndEvent_whenAssigneeIsExecutive() {
        givenRequester();
        givenAssignee(user(EXECUTIVE, "EXECUTIVE"));
        givenApprovalSaved();

        Approval approval = submit();

        assertPendingApproval(approval);
        assertSubmitEventSaved();
    }

    // 경영진이 아닌 사람은 수신자로 지정할 수 없다
    @Test
    void submit_throwsInvalidAssignee_whenNotExecutive() {
        givenRequester();
        givenAssignee(user(EXECUTIVE, "ACCOUNTANT"));

        assertError(ErrorCode.INVALID_ASSIGNEE);
    }

    // 사용이 중지된 경영진도 지정할 수 없다
    @Test
    void submit_throwsInvalidAssignee_whenInactive() {
        givenRequester();
        givenAssignee(inactiveExecutive());

        assertError(ErrorCode.INVALID_ASSIGNEE);
    }

    // 같은 계약에 대기 중인 결재가 있으면 또 올릴 수 없다
    @Test
    void submit_throwsInProgress_whenPendingExists() {
        givenRequester();
        givenAssignee(user(EXECUTIVE, "EXECUTIVE"));
        givenPendingApproval();

        assertError(ErrorCode.APPROVAL_IN_PROGRESS);
    }

    // user_account에 없는 사람은 상신할 수 없다
    @Test
    void submit_throws403_whenUserNotSynced() {
        given(userAccountRepository.findByKeycloakSub("sub-2")).willReturn(Optional.empty());

        assertThatThrownBy(this::submit).isInstanceOf(AccessDeniedException.class);
        verify(approvalRepository, never()).save(any());
    }

    private void givenRequester() {
        given(userAccountRepository.findByKeycloakSub("sub-2")).willReturn(Optional.of(user(PM, "PM")));
    }

    private void givenAssignee(UserAccount assignee) {
        given(userAccountRepository.findById(EXECUTIVE)).willReturn(Optional.of(assignee));
    }

    // 저장하면 DB처럼 번호 100이 붙는다
    private void givenApprovalSaved() {
        given(approvalRepository.save(any())).willAnswer(call -> {
            Approval saved = call.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 100L);
            return saved;
        });
    }

    private void givenPendingApproval() {
        given(approvalRepository.existsByContractIdAndStatus(CONTRACT, ApprovalStatus.PENDING)).willReturn(true);
    }

    private Approval submit() {
        Jwt jwt = Jwt.withTokenValue("sample").header("alg", "RS256").subject("sub-2").build();
        return approvalSubmitService.submit(jwt, ApprovalType.CONTRACT_CHANGE, CONTRACT, EXECUTIVE);
    }

    private void assertPendingApproval(Approval approval) {
        assertThat(approval.getStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(approval.getContractId()).isEqualTo(CONTRACT);
        assertThat(approval.getRequesterId()).isEqualTo(PM);
        assertThat(approval.getAssigneeId()).isEqualTo(EXECUTIVE);
    }

    private void assertSubmitEventSaved() {
        ArgumentCaptor<ApprovalEvent> event = ArgumentCaptor.forClass(ApprovalEvent.class);
        verify(approvalEventRepository).save(event.capture());
        assertThat(event.getValue().getApprovalId()).isEqualTo(100L);
        assertThat(event.getValue().getActorId()).isEqualTo(PM);
        assertThat(event.getValue().getAction()).isEqualTo(ApprovalAction.SUBMIT);
    }

    private void assertError(ErrorCode expected) {
        assertThatThrownBy(this::submit)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
        verify(approvalRepository, never()).save(any());
        verify(approvalEventRepository, never()).save(any());
    }

    private UserAccount inactiveExecutive() {
        UserAccount inactive = user(EXECUTIVE, "EXECUTIVE");
        ReflectionTestUtils.setField(inactive, "active", false);
        return inactive;
    }

    private UserAccount user(Long id, String role) {
        UserAccount user = UserAccount.create("sub-" + id, "10000" + id, "이름" + id,
                "user" + id + "@premis.example", role, OffsetDateTime.now());
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
