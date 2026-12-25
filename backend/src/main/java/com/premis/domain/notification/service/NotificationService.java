package com.premis.domain.notification.service;

/*
 * 1225_백종민_알림을 보내고, 내가 받은 알림을 조회하고 읽음으로 바꾸는 서비스 추가
 */

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.premis.domain.notification.dto.NotificationCountResponse;
import com.premis.domain.notification.dto.NotificationResponse;
import com.premis.domain.notification.entity.Notification;
import com.premis.domain.notification.entity.NotificationLinkType;
import com.premis.domain.notification.entity.NotificationType;
import com.premis.domain.notification.repository.NotificationRepository;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.common.PageResponse;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

@Service
@Transactional(readOnly = true)
public class NotificationService {

    private static final int PAGE_SIZE = 20;

    private final NotificationRepository notificationRepository;
    private final UserAccountRepository userAccountRepository;

    public NotificationService(NotificationRepository notificationRepository,
                               UserAccountRepository userAccountRepository) {
        this.notificationRepository = notificationRepository;
        this.userAccountRepository = userAccountRepository;
    }

    // 다른 기능이 알림을 보낼 때 부른다. 부른 쪽이 실패하면 알림도 남지 않는다.
    @Transactional
    public void send(Long recipientId, NotificationType type, String title, NotificationLinkType linkType, Long linkId) {
        notificationRepository.save(Notification.create(recipientId, type, title, linkType, linkId));
    }

    // isRead: false 안 읽은 것만 · true 읽은 것만 · 없으면 전체
    public PageResponse<NotificationResponse> getNotifications(Jwt jwt, Boolean isRead, int page) {
        checkPage(page);
        return PageResponse.of(notificationRepository.search(currentUserId(jwt), isRead, newestFirst(page))
                .map(NotificationResponse::from));
    }

    public NotificationCountResponse countUnread(Jwt jwt) {
        return new NotificationCountResponse(
                notificationRepository.countByRecipientIdAndReadFalse(currentUserId(jwt)));
    }

    // 이미 읽은 알림을 다시 불러도 오류 없이 그대로 둔다
    @Transactional
    public NotificationResponse read(Jwt jwt, Long notificationId) {
        Notification notification = find(notificationId);
        notification.markRead(currentUserId(jwt));
        return NotificationResponse.from(notification);
    }

    @Transactional
    public NotificationCountResponse readAll(Jwt jwt) {
        return new NotificationCountResponse(notificationRepository.markAllRead(currentUserId(jwt)));
    }

    private void checkPage(int page) {
        if (page < 0) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
    }

    private PageRequest newestFirst(int page) {
        return PageRequest.of(page, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id"));
    }

    private Notification find(Long notificationId) {
        return notificationRepository.findById(notificationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND));
    }

    // 토큰의 sub로 user_account.id를 찾는다
    private Long currentUserId(Jwt jwt) {
        return userAccountRepository.findByKeycloakSub(jwt.getSubject())
                .map(UserAccount::getId)
                .orElseThrow(() -> new AccessDeniedException("user_account에 없는 사용자"));
    }
}
