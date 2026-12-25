package com.premis.domain.approval.service;

/*
 * 1223_백종민_결재 올리기 공통 서비스 테스트 추가
 * 1224_백종민_반려된 결재를 다시 올릴 수 있는 조건 테스트 추가
 * 1225_백종민_결재를 올리면 수신자에게 알림을 보내는지 확인하는 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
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
    private static final long REJECTED = 90L;

    @Mock
    private ApprovalRepository approvalRepository;

    @Mock
    private ApprovalEventRepository approvalEventRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private ApprovalNotifier approvalNotifier;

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
        assertEventSaved(ApprovalAction.SUBMIT);
        verify(approvalNotifier).notifyRequested(approval);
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

    // 반려된 결재를 다시 올리면 새 결재에 이전 번호가 남고 이력은 RESUBMIT이다
    @Test
    void resubmit_savesNewApproval_whenRejected() {
        givenAssignee(user(EXECUTIVE, "EXECUTIVE"));
        givenApprovalSaved();

        Approval approval = approvalSubmitService.resubmit(decided(ApprovalStatus.REJECTED), EXECUTIVE);

        assertPendingApproval(approval);
        assertThat(approval.getPrevApprovalId()).isEqualTo(REJECTED);
        assertEventSaved(ApprovalAction.RESUBMIT);
        verify(approvalNotifier).notifyRequested(approval);
    }

    // 다시 올릴 때도 같은 계약에 대기 중인 결재가 있으면 막는다
    @Test
    void resubmit_throwsInProgress_whenPendingExists() {
        givenAssignee(user(EXECUTIVE, "EXECUTIVE"));
        givenPendingApproval();

        assertError(() -> approvalSubmitService.resubmit(decided(ApprovalStatus.REJECTED), EXECUTIVE),
                ErrorCode.APPROVAL_IN_PROGRESS);
    }

    // 내가 올렸고 반려된 결재면 찾아서 돌려준다
    @Test
    void findResubmittable_returnsApproval_whenRejectedAndMine() {
        givenRequester();
        givenFound(decided(ApprovalStatus.REJECTED));

        assertThat(findResubmittable("sub-2").getId()).isEqualTo(REJECTED);
    }

    // 다른 PM이 올린 결재는 403
    @Test
    void findResubmittable_throws403_whenNotRequester() {
        given(userAccountRepository.findByKeycloakSub("sub-3")).willReturn(Optional.of(user(3L, "PM")));
        givenFound(decided(ApprovalStatus.REJECTED));

        assertError(() -> findResubmittable("sub-3"), ErrorCode.NOT_APPROVAL_REQUESTER);
    }

    // 반려가 아니면 409. 기각은 새로 등록하라고 따로 안내한다
    @Test
    void findResubmittable_throws409_whenNotRejected() {
        givenRequester();

        assertNotResubmittable(pending(), ErrorCode.APPROVAL_NOT_REJECTED);
        assertNotResubmittable(decided(ApprovalStatus.APPROVED), ErrorCode.APPROVAL_NOT_REJECTED);
        assertNotResubmittable(decided(ApprovalStatus.DISMISSED), ErrorCode.APPROVAL_DISMISSED);
    }

    // 이미 다시 올린 결재는 또 올릴 수 없다
    @Test
    void findResubmittable_throws409_whenAlreadyResubmitted() {
        givenRequester();
        givenFound(decided(ApprovalStatus.REJECTED));
        given(approvalRepository.existsByPrevApprovalId(REJECTED)).willReturn(true);

        assertError(() -> findResubmittable("sub-2"), ErrorCode.APPROVAL_ALREADY_RESUBMITTED);
    }

    // 없는 결재면 404
    @Test
    void findResubmittable_throws404_whenMissing() {
        given(approvalRepository.findByIdForUpdate(REJECTED)).willReturn(Optional.empty());

        assertError(() -> findResubmittable("sub-2"), ErrorCode.APPROVAL_NOT_FOUND);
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

    private void givenFound(Approval approval) {
        given(approvalRepository.findByIdForUpdate(REJECTED)).willReturn(Optional.of(approval));
    }

    // PM이 올린 90번 대기 결재
    private Approval pending() {
        Approval approval = Approval.submit(ApprovalType.CONTRACT_CHANGE, CONTRACT, PM, EXECUTIVE);
        ReflectionTestUtils.setField(approval, "id", REJECTED);
        return approval;
    }

    private Approval decided(ApprovalStatus status) {
        Approval approval = pending();
        ReflectionTestUtils.setField(approval, "status", status);
        return approval;
    }

    private Approval submit() {
        return approvalSubmitService.submit(token("sub-2"), ApprovalType.CONTRACT_CHANGE, CONTRACT, EXECUTIVE);
    }

    private Approval findResubmittable(String sub) {
        return approvalSubmitService.findResubmittable(token(sub), REJECTED);
    }

    private Jwt token(String sub) {
        return Jwt.withTokenValue("sample").header("alg", "RS256").subject(sub).build();
    }

    private void assertPendingApproval(Approval approval) {
        assertThat(approval.getStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(approval.getContractId()).isEqualTo(CONTRACT);
        assertThat(approval.getRequesterId()).isEqualTo(PM);
        assertThat(approval.getAssigneeId()).isEqualTo(EXECUTIVE);
    }

    private void assertEventSaved(ApprovalAction action) {
        ArgumentCaptor<ApprovalEvent> event = ArgumentCaptor.forClass(ApprovalEvent.class);
        verify(approvalEventRepository).save(event.capture());
        assertThat(event.getValue().getApprovalId()).isEqualTo(100L);
        assertThat(event.getValue().getActorId()).isEqualTo(PM);
        assertThat(event.getValue().getAction()).isEqualTo(action);
    }

    private void assertNotResubmittable(Approval approval, ErrorCode expected) {
        givenFound(approval);
        assertError(() -> findResubmittable("sub-2"), expected);
    }

    private void assertError(ErrorCode expected) {
        assertError(this::submit, expected);
    }

    private void assertError(ThrowingCallable work, ErrorCode expected) {
        assertThatThrownBy(work)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
        verify(approvalRepository, never()).save(any());
        verify(approvalEventRepository, never()).save(any());
        verify(approvalNotifier, never()).notifyRequested(any());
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
