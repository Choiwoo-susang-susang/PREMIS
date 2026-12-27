package com.premis.domain.notification.entity;

/*
 * 1225_백종민_받는 사람, 내용, 읽음 여부를 담는 알림 엔티티 추가
 */

import java.time.OffsetDateTime;

import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "notification", schema = "app")
public class Notification {

    private static final int TITLE_LENGTH = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recipient_id", nullable = false)
    private Long recipientId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private NotificationType type;

    @Column(name = "title", nullable = false, length = TITLE_LENGTH)
    private String title;

    // 열 화면이 없는 알림은 둘 다 비워 둔다
    @Enumerated(EnumType.STRING)
    @Column(name = "link_type", length = 30)
    private NotificationLinkType linkType;

    @Column(name = "link_id")
    private Long linkId;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public static Notification create(Long recipientId, NotificationType type, String title,
                                      NotificationLinkType linkType, Long linkId) {
        Notification notification = new Notification();
        notification.recipientId = recipientId;
        notification.type = type;
        notification.title = cut(title);
        notification.linkType = linkType;
        notification.linkId = linkId;
        notification.createdAt = OffsetDateTime.now();
        return notification;
    }

    // 받은 사람만 읽음으로 바꿀 수 있다
    public void markRead(Long userId) {
        if (!recipientId.equals(userId)) {
            throw new BusinessException(ErrorCode.NOT_NOTIFICATION_RECIPIENT);
        }
        this.read = true;
    }

    // 제목이 칸보다 길면 저장이 실패해 결재까지 취소되므로 뒤를 자른다
    private static String cut(String title) {
        return title.length() <= TITLE_LENGTH ? title : title.substring(0, TITLE_LENGTH);
    }
}