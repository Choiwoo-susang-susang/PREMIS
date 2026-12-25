package com.premis.domain.approval.service;

/*
 * 1225_백종민_결재를 올리거나 처리하면 상대방에게 알림을 보내는 서비스 추가
 */

import org.springframework.stereotype.Component;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.notification.entity.NotificationLinkType;
import com.premis.domain.notification.entity.NotificationType;
import com.premis.domain.notification.service.NotificationService;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;

@Component
public class ApprovalNotifier {

    private final NotificationService notificationService;
    private final UserAccountRepository userAccountRepository;

    public ApprovalNotifier(NotificationService notificationService, UserAccountRepository userAccountRepository) {
        this.notificationService = notificationService;
        this.userAccountRepository = userAccountRepository;
    }

    // 올리거나 다시 올리면 수신자에게 보낸다
    public void notifyRequested(Approval approval) {
        String title = userName(approval.getRequesterId()) + "님이 " + typeName(approval.getType()) + " 결재를 요청했습니다.";
        send(approval.getAssigneeId(), NotificationType.APPROVAL_REQUESTED, title, approval);

    }

    // 승인·반려·기각하면 올린 사람에게 보낸다. targetName은 건물·호실·임차인 이름이고 없으면 null이다
    public void notifyDecided(Approval approval, String targetName) {
        String subject = (targetName == null ? "" : targetName + " ") + typeName(approval.getType()) + " 결재가 ";
        switch (approval.getStatus()) {
            case APPROVED -> sendResult(approval, NotificationType.APPROVAL_APPROVED, subject + "승인되었습니다.");
            case REJECTED -> sendResult(approval, NotificationType.APPROVAL_REJECTED, subject + "반려되었습니다.");
            case DISMISSED -> sendResult(approval, NotificationType.APPROVAL_DISMISSED, subject + "기각되었습니다.");
            case PENDING -> throw new IllegalStateException("결재 " + approval.getId() + "번은 아직 처리되지 않았습니다.");
        }
    }

    private void sendResult(Approval approval, NotificationType type, String title) {
        send(approval.getRequesterId(), type, title, approval);
    }

    private void send(Long recipientId, NotificationType type, String title, Approval approval) {
        notificationService.send(recipientId, type, title, NotificationLinkType.APPROVAL, approval.getId());
    }

    private String userName(Long userId) {
        return userAccountRepository.findById(userId).map(UserAccount::getName).orElse("알 수 없는 사용자");
    }

    private String typeName(ApprovalType type) {
        return switch (type) {
            case CONTRACT_CHANGE -> "계약";
            case MASTER_LEASE -> "마스터리스";
            case REPORT -> "월간 보고서";
        };
    }
}
