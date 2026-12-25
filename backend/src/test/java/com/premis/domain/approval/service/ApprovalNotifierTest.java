package com.premis.domain.approval.service;

/*
 * 1225_백종민_결재 알림이 맞는 사람에게 맞는 문구로 가는지 확인하는 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.notification.entity.NotificationLinkType;
import com.premis.domain.notification.entity.NotificationType;
import com.premis.domain.notification.service.NotificationService;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;

@ExtendWith(MockitoExtension.class)
class ApprovalNotifierTest {

    private static final long APPROVAL = 100L;
    private static final long PM = 2L;
    private static final long EXECUTIVE = 7L;

    @Mock
    private NotificationService notificationService;

    @Mock
    private UserAccountRepository userAccountRepository;

    @InjectMocks
    private ApprovalNotifier approvalNotifier;

    // 올리면 수신자에게 올린 사람 이름과 함께 알린다
    @Test
    void notifyRequested_sendsToAssignee_whenSubmitted() {
        given(userAccountRepository.findById(PM)).willReturn(Optional.of(UserAccount.create(
                "sub-2", "170001", "임시우", "pm@premis.example", "PM", OffsetDateTime.now())));

        approvalNotifier.notifyRequested(pending(ApprovalType.CONTRACT_CHANGE));

        verifySent(EXECUTIVE, NotificationType.APPROVAL_REQUESTED, "임시우님이 계약 결재를 요청했습니다.");
    }

    // 승인하면 올린 사람에게 대상 이름과 함께 알린다
    @Test
    void notifyDecided_sendsToRequester_whenApproved() {
        Approval approval = pending(ApprovalType.CONTRACT_CHANGE);
        approval.approve(EXECUTIVE);

        approvalNotifier.notifyDecided(approval, "강남빌딩 302호 · 가나상사");

        verifySent(PM, NotificationType.APPROVAL_APPROVED, "강남빌딩 302호 · 가나상사 계약 결재가 승인되었습니다.");
    }

    // 반려 알림도 올린 사람에게 간다
    @Test
    void notifyDecided_sendsToRequester_whenRejected() {
        Approval approval = pending(ApprovalType.REPORT);
        approval.reject(EXECUTIVE, "숫자 확인");

        approvalNotifier.notifyDecided(approval, "2026년 11월");

        verifySent(PM, NotificationType.APPROVAL_REJECTED, "2026년 11월 월간 보고서 결재가 반려되었습니다.");
    }

    // 대상 이름이 없으면 종류만으로 문구를 만든다
    @Test
    void notifyDecided_omitsTarget_whenNameMissing() {
        Approval approval = pending(ApprovalType.MASTER_LEASE);
        approval.dismiss(EXECUTIVE, "계약 안 함");

        approvalNotifier.notifyDecided(approval, null);

        verifySent(PM, NotificationType.APPROVAL_DISMISSED, "마스터리스 결재가 기각되었습니다.");
    }

    // 아직 처리하지 않은 결재로 결과 알림을 보내면 코드 오류로 막는다
    @Test
    void notifyDecided_throws_whenPending() {
        assertThatThrownBy(() -> approvalNotifier.notifyDecided(pending(ApprovalType.REPORT), null))
                .isInstanceOf(IllegalStateException.class);
    }

    private Approval pending(ApprovalType type) {
        Approval approval = Approval.submit(type, 10L, PM, EXECUTIVE);
        ReflectionTestUtils.setField(approval, "id", APPROVAL);
        return approval;
    }

    private void verifySent(long recipientId, NotificationType type, String title) {
        verify(notificationService).send(recipientId, type, title, NotificationLinkType.APPROVAL, APPROVAL);
    }
}
