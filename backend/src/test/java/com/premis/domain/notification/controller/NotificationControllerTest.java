package com.premis.domain.notification.controller;

/*
 * 1225_백종민_알림 API의 응답 코드와 조건 전달 테스트 추가
 */

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.premis.domain.notification.dto.NotificationCountResponse;
import com.premis.domain.notification.dto.NotificationResponse;
import com.premis.domain.notification.entity.NotificationLinkType;
import com.premis.domain.notification.entity.NotificationType;
import com.premis.domain.notification.service.NotificationService;
import com.premis.global.common.PageResponse;
import com.premis.global.config.CorsConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;

@WebMvcTest(NotificationController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    // 테스트에서는 Keycloak에 접속하지 않도록 토큰 해석기를 가짜로 둔다
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private NotificationService notificationService;

    // 토큰이 없으면 401
    @Test
    void notifications_returns401_whenNoToken() throws Exception {
        mockMvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        verifyNoInteractions(notificationService);
    }

    // 안 읽은 것만 달라고 하면 조건을 넘기고, 읽음 여부를 isRead로 돌려준다
    @Test
    void notifications_returnsPage_whenUnreadOnly() throws Exception {
        given(notificationService.getNotifications(any(Jwt.class), eq(false), eq(1)))
                .willReturn(new PageResponse<>(List.of(row(false)), 1, 20, 21, 2));

        mockMvc.perform(get("/api/notifications").param("isRead", "false").param("page", "1").with(role("PM")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].notificationId").value(50))
                .andExpect(jsonPath("$.data.content[0].isRead").value(false))
                .andExpect(jsonPath("$.data.content[0].linkType").value("APPROVAL"))
                .andExpect(jsonPath("$.data.totalPages").value(2));
    }

    // 안 읽은 수를 돌려준다
    @Test
    void unreadCount_returnsCount_whenExecutive() throws Exception {
        given(notificationService.countUnread(any(Jwt.class))).willReturn(new NotificationCountResponse(3));

        mockMvc.perform(get("/api/notifications/unread-count").with(role("EXECUTIVE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(3));
    }

    // 읽음으로 바꾸면 바뀐 알림을 돌려준다
    @Test
    void read_returns200_whenMine() throws Exception {
        given(notificationService.read(any(Jwt.class), eq(50L))).willReturn(row(true));

        mockMvc.perform(patch("/api/notifications/50/read").with(role("PM")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isRead").value(true));
    }

    // 남의 알림이면 403과 안내 문구
    @Test
    void read_returns403_whenNotMine() throws Exception {
        given(notificationService.read(any(Jwt.class), eq(50L)))
                .willThrow(new BusinessException(ErrorCode.NOT_NOTIFICATION_RECIPIENT));

        mockMvc.perform(patch("/api/notifications/50/read").with(role("PM")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("본인이 받은 알림만 읽음으로 바꿀 수 있습니다."));
    }

    // 모두 읽음은 바뀐 건수를 돌려준다
    @Test
    void readAll_returnsCount_whenAccountant() throws Exception {
        given(notificationService.readAll(any(Jwt.class))).willReturn(new NotificationCountResponse(2));

        mockMvc.perform(patch("/api/notifications/read-all").with(role("ACCOUNTANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(2));
    }

    private NotificationResponse row(boolean isRead) {
        return new NotificationResponse(50L, NotificationType.APPROVAL_APPROVED, "계약 결재가 승인되었습니다.",
                NotificationLinkType.APPROVAL, 100L, isRead, null);
    }

    private RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
