package com.premis.domain.notification.dto;

/*
 * 1225_백종민_알림 목록 한 줄에 보여 줄 내용을 담는 응답 DTO 추가
 */

import java.time.OffsetDateTime;

import com.premis.domain.notification.entity.Notification;
import com.premis.domain.notification.entity.NotificationLinkType;
import com.premis.domain.notification.entity.NotificationType;

public record NotificationResponse(
        Long notificationId,
        NotificationType type,
        String title,
        NotificationLinkType linkType,
        Long linkId,
        boolean isRead,
        OffsetDateTime createdAt) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getLinkType(),
                notification.getLinkId(),
                notification.isRead(),
                notification.getCreatedAt());
    }
}