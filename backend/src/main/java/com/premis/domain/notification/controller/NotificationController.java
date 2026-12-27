package com.premis.domain.notification.controller;

/*
 * 1225_백종민_알림 목록, 안 읽은 수, 읽음, 모두 읽음 API 추가
 */

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.premis.domain.notification.dto.NotificationCountResponse;
import com.premis.domain.notification.dto.NotificationResponse;
import com.premis.domain.notification.service.NotificationService;
import com.premis.global.common.ApiResponse;
import com.premis.global.common.PageResponse;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<PageResponse<NotificationResponse>> notifications(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Boolean isRead,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponse.ok(notificationService.getNotifications(jwt, isRead, page));
    }

    @GetMapping("/unread-count")
    public ApiResponse<NotificationCountResponse> unreadCount(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(notificationService.countUnread(jwt));
    }

    @PatchMapping("/{id}/read")
    public ApiResponse<NotificationResponse> read(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ApiResponse.ok(notificationService.read(jwt, id));
    }

    @PatchMapping("/read-all")
    public ApiResponse<NotificationCountResponse> readAll(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(notificationService.readAll(jwt));
    }
}