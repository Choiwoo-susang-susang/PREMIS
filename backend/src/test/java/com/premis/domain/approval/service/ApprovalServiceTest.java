package com.premis.domain.approval.service;

/*
 * 1221_백종민_결재함 보기(받은·올린) 조건 변환, 이름 채우기, 수신자 후보 확인
 * 1222_백종민_결재 상세, 승인·반려·기각 처리와 이력·처리기 호출 확인 추가
 * 1223_백종민_목록과 상세에 결재 대상 정보가 붙는지 확인하는 테스트 추가
 * 1225_백종민_결재를 처리하면 알림을 보내는지 확인하는 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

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

@ExtendWith(MockitoExtension.class)
class ApprovalServiceTest {

    @Mock
    private ApprovalRepository approvalRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private ApprovalEventRepository approvalEventRepository;

    @Mock
    private ApprovalNotifier approvalNotifier;

    @Mock
    private ApprovalTargetHandler contractHandler;

    @Mock
    private ApprovalTargetReader contractReader;

    private ApprovalService approvalService;

    // 계약의 처리기와 조회기만 있고 마스터리스·보고서 것은 없는 상태로 만든다
    @BeforeEach
    void setUp() {
        given(contractHandler.type()).willReturn(ApprovalType.CONTRACT_CHANGE);
        given(contractReader.type()).willReturn(ApprovalType.CONTRACT_CHANGE);
        lenient().when(contractReader.findChange(any())).thenReturn(ApprovalTargetChange.EMPTY);
        approvalService = new ApprovalService(approvalRepository, approvalEventRepository,
                userAccountRepository, approvalNotifier, List.of(contractHandler), List.of(contractReader));
    }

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
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT);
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

    // 계약 결재에는 올린 종류와 대상 이름이 붙고, 조회기가 없는 마스터리스는 비어 있다
    @Test
    void getApprovals_fillsTargets_whenReaderExists() {
        givenFound(pending(ApprovalType.CONTRACT_CHANGE), pending(ApprovalType.MASTER_LEASE));
        givenTarget("RENEWAL", "강남빌딩 302호 · 가나상사");

        List<ApprovalResponse> rows = approvalService.getApprovals(token("sub-pm"), null, null, null, 0).content();

        assertThat(rows.get(0).changeType()).isEqualTo("RENEWAL");
        assertThat(rows.get(0).targetName()).isEqualTo("강남빌딩 302호 · 가나상사");
        assertThat(rows.get(1).changeType()).isNull();
        assertThat(rows.get(1).targetName()).isNull();
    }

    // 상세에는 대상 이름과 함께 기존 조건, 새 조건이 붙는다
    @Test
    void getApproval_returnsBeforeAndAfter_whenReaderExists() {
        given(approvalRepository.findById(100L)).willReturn(Optional.of(pending(ApprovalType.CONTRACT_CHANGE)));
        givenTarget("CORRECTION", "강남빌딩 302호 · 가나상사");
        given(contractReader.findChange(100L)).willReturn(new ApprovalTargetChange("기존 조건", "새 조건"));

        ApprovalDetailResponse result = approvalService.getApproval(100L);

        assertThat(result.changeType()).isEqualTo("CORRECTION");
        assertThat(result.targetName()).isEqualTo("강남빌딩 302호 · 가나상사");
        assertThat(result.before()).isEqualTo("기존 조건");
        assertThat(result.after()).isEqualTo("새 조건");
    }

    // 수신자 후보는 사용 중인 경영진만 이름순으로 준다
    @Test
    void getApprovers_returnsExecutives_whenCalled() {
        given(userAccountRepository.findByRoleAndActiveTrueOrderByNameAsc("EXECUTIVE"))
                .willReturn(List.of(user(1L, "김경영", "EXECUTIVE"), user(3L, "박경영", "EXECUTIVE")));

        List<ApproverResponse> result = approvalService.getApprovers();

        assertThat(result).containsExactly(new ApproverResponse(1L, "김경영"), new ApproverResponse(3L, "박경영"));
    }

    // 상세는 이력의 처리자 이름까지 채워 준다
    @Test
    void getApproval_returnsEventsWithNames_whenFound() {
        Approval approval = pending(ApprovalType.CONTRACT_CHANGE);
        given(approvalRepository.findById(100L)).willReturn(Optional.of(approval));
        given(approvalEventRepository.findByApprovalIdOrderByIdAsc(100L))
                .willReturn(List.of(ApprovalEvent.of(100L, 2L, ApprovalAction.SUBMIT, null)));
        given(userAccountRepository.findAllById(anyIterable()))
                .willReturn(List.of(user(2L, "피엠", "PM"), user(7L, "경영진", "EXECUTIVE")));

        ApprovalDetailResponse result = approvalService.getApproval(100L);

        assertThat(result.assigneeName()).isEqualTo("경영진");
        assertThat(result.events()).hasSize(1);
        assertThat(result.events().get(0).actorName()).isEqualTo("피엠");
    }

    // 없는 결재 번호면 404 오류 코드
    @Test
    void getApproval_throwsNotFound_whenMissing() {
        given(approvalRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> approvalService.getApproval(999L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.APPROVAL_NOT_FOUND);
    }

    // 승인하면 이력을 남기고 계약 처리기를 부른다
    @Test
    void approve_savesEventAndCallsHandler_whenAssignee() {
        Approval approval = pending(ApprovalType.CONTRACT_CHANGE);
        givenActor(7L);
        given(approvalRepository.findByIdForUpdate(100L)).willReturn(Optional.of(approval));

        ApprovalDetailResponse result = approvalService.approve(token("sub-7"), 100L, " 확인했습니다 ");

        assertThat(result.status()).isEqualTo(ApprovalStatus.APPROVED);
        ApprovalEvent event = savedEvent();
        assertThat(event.getAction()).isEqualTo(ApprovalAction.APPROVE);
        assertThat(event.getActorId()).isEqualTo(7L);
        assertThat(event.getComment()).isEqualTo("확인했습니다");
        verify(contractHandler).onApproved(approval);
    }

    // 처리하면 대상 이름과 함께 알림을 보낸다
    @Test
    void approve_notifiesWithTargetName_whenDecided() {
        Approval approval = pending(ApprovalType.CONTRACT_CHANGE);
        givenActor(7L);
        given(approvalRepository.findByIdForUpdate(100L)).willReturn(Optional.of(approval));
        givenTarget("NEW", "강남빌딩 302호 · 가나상사");

        approvalService.approve(token("sub-7"), 100L, null);

        verify(approvalNotifier).notifyDecided(approval, "강남빌딩 302호 · 가나상사");
    }

    // 반려하면 사유를 결재와 이력에 남기고 반려 처리기를 부른다
    @Test
    void reject_savesReasonAndCallsHandler_whenAssignee() {
        Approval approval = pending(ApprovalType.CONTRACT_CHANGE);
        givenActor(7L);
        given(approvalRepository.findByIdForUpdate(100L)).willReturn(Optional.of(approval));

        ApprovalDetailResponse result = approvalService.reject(token("sub-7"), 100L, "임대료 확인");

        assertThat(result.rejectReason()).isEqualTo("임대료 확인");
        ApprovalEvent event = savedEvent();
        assertThat(event.getAction()).isEqualTo(ApprovalAction.REJECT);
        assertThat(event.getComment()).isEqualTo("임대료 확인");
        verify(contractHandler).onRejected(approval);
        verify(approvalNotifier).notifyDecided(approval, null);
    }

    // 처리기가 아직 없는 종류(마스터리스)도 결재 상태와 이력은 남는다
    @Test
    void dismiss_changesStatusOnly_whenNoHandler() {
        Approval approval = pending(ApprovalType.MASTER_LEASE);
        givenActor(7L);
        given(approvalRepository.findByIdForUpdate(100L)).willReturn(Optional.of(approval));

        ApprovalDetailResponse result = approvalService.dismiss(token("sub-7"), 100L, "계약 안 함");

        assertThat(result.status()).isEqualTo(ApprovalStatus.DISMISSED);
        assertThat(savedEvent().getAction()).isEqualTo(ApprovalAction.DISMISS);
        verify(contractHandler, never()).onDismissed(any());
        verify(approvalNotifier).notifyDecided(approval, null);
    }

    // 수신자가 아니면 이력도 안 남고 처리기도 안 부르고 알림도 안 간다
    @Test
    void approve_doesNothing_whenNotAssignee() {
        givenActor(8L);
        given(approvalRepository.findByIdForUpdate(100L))
                .willReturn(Optional.of(pending(ApprovalType.CONTRACT_CHANGE)));

        assertThatThrownBy(() -> approvalService.approve(token("sub-8"), 100L, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.NOT_APPROVAL_ASSIGNEE);

        verify(approvalEventRepository, never()).save(any());
        verify(contractHandler, never()).onApproved(any());
        verify(approvalNotifier, never()).notifyDecided(any(), any());
    }

    // 상신자 2번, 수신자 7번인 대기 결재 100번
    private Approval pending(ApprovalType type) {
        Approval approval = Approval.submit(type, 10L, 2L, 7L);
        ReflectionTestUtils.setField(approval, "id", 100L);
        return approval;
    }

    // 마스터리스 결재는 번호를 200으로 바꿔 계약 결재와 구분한다
    private void givenFound(Approval contract, Approval masterLease) {
        ReflectionTestUtils.setField(masterLease, "id", 200L);
        given(approvalRepository.search(isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(contract, masterLease)));
    }

    // 계약 조회기는 계약 결재 100번만 받아야 한다
    private void givenTarget(String changeType, String targetName) {
        given(contractReader.findSummaries(List.of(100L)))
                .willReturn(Map.of(100L, new ApprovalTargetSummary(changeType, targetName)));
    }

    private void givenActor(Long id) {
        given(userAccountRepository.findByKeycloakSub("sub-" + id))
                .willReturn(Optional.of(user(id, "경영진", "EXECUTIVE")));
    }

    private ApprovalEvent savedEvent() {
        ArgumentCaptor<ApprovalEvent> captor = ArgumentCaptor.forClass(ApprovalEvent.class);
        verify(approvalEventRepository).save(captor.capture());
        return captor.getValue();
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