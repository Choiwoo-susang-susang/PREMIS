package com.premis.domain.notification.service;

/*
 * 1225_백종민_내 알림만 보고 읽을 수 있는지 확인하는 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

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

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    private static final long ME = 2L;
    private static final long OTHER = 7L;
    private static final long NOTIFICATION = 50L;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @InjectMocks
    private NotificationService notificationService;

    // 보낸 알림은 안 읽은 상태로 저장된다
    @Test
    void send_savesUnread_whenCalled() {
        notificationService.send(ME, NotificationType.APPROVAL_APPROVED, "승인", NotificationLinkType.APPROVAL, 100L);

        Notification saved = savedNotification();
        assertThat(saved.getRecipientId()).isEqualTo(ME);
        assertThat(saved.getLinkId()).isEqualTo(100L);
        assertThat(saved.isRead()).isFalse();
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    // 제목이 200자를 넘으면 잘라서 저장한다
    @Test
    void send_cutsTitle_whenTooLong() {
        notificationService.send(ME, NotificationType.APPROVAL_APPROVED, "가".repeat(201), null, null);

        assertThat(savedNotification().getTitle()).hasSize(200);
    }

    // 목록은 토큰의 사용자가 받은 것만 최신순으로 찾는다
    @Test
    void getNotifications_searchesMineNewestFirst_whenCalled() {
        givenMe();
        given(notificationRepository.search(eq(ME), eq(false), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(notification(ME))));

        PageResponse<NotificationResponse> result = notificationService.getNotifications(token(), false, 0);

        assertThat(result.content()).extracting(NotificationResponse::notificationId).containsExactly(NOTIFICATION);
        assertThat(searchedPage().getSort().toString()).isEqualTo("id: DESC");
    }

    // 쪽 번호가 음수면 400
    @Test
    void getNotifications_throws400_whenPageNegative() {
        assertError(() -> notificationService.getNotifications(token(), null, -1), ErrorCode.INVALID_INPUT);
    }

    // user_account에 없는 사람은 볼 수 없다
    @Test
    void countUnread_throws403_whenUserNotSynced() {
        given(userAccountRepository.findByKeycloakSub("sub-2")).willReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.countUnread(token())).isInstanceOf(AccessDeniedException.class);
    }

    // 내 알림을 읽으면 읽음으로 바뀌고, 한 번 더 읽어도 오류가 없다
    @Test
    void read_marksRead_whenMine() {
        givenMe();
        given(notificationRepository.findById(NOTIFICATION)).willReturn(Optional.of(notification(ME)));

        assertThat(notificationService.read(token(), NOTIFICATION).isRead()).isTrue();
        assertThat(notificationService.read(token(), NOTIFICATION).isRead()).isTrue();
    }

    // 남의 알림은 403이고 읽음으로 바뀌지 않는다
    @Test
    void read_throws403_whenNotMine() {
        Notification others = notification(OTHER);
        givenMe();
        given(notificationRepository.findById(NOTIFICATION)).willReturn(Optional.of(others));

        assertError(() -> notificationService.read(token(), NOTIFICATION), ErrorCode.NOT_NOTIFICATION_RECIPIENT);
        assertThat(others.isRead()).isFalse();
    }

    // 없는 알림이면 404
    @Test
    void read_throws404_whenMissing() {
        given(notificationRepository.findById(NOTIFICATION)).willReturn(Optional.empty());

        assertError(() -> notificationService.read(token(), NOTIFICATION), ErrorCode.NOTIFICATION_NOT_FOUND);
    }

    // 모두 읽음은 바뀐 건수를 돌려준다
    @Test
    void readAll_returnsCount_whenCalled() {
        givenMe();
        given(notificationRepository.markAllRead(ME)).willReturn(3);

        assertThat(notificationService.readAll(token()).count()).isEqualTo(3);
    }

    private void givenMe() {
        UserAccount me = UserAccount.create("sub-2", "170001", "임시우", "pm@premis.example", "PM", OffsetDateTime.now());
        ReflectionTestUtils.setField(me, "id", ME);
        given(userAccountRepository.findByKeycloakSub("sub-2")).willReturn(Optional.of(me));
    }

    private Notification notification(Long recipientId) {
        Notification notification = Notification.create(recipientId, NotificationType.APPROVAL_APPROVED,
                "계약 결재가 승인되었습니다.", NotificationLinkType.APPROVAL, 100L);
        ReflectionTestUtils.setField(notification, "id", NOTIFICATION);
        return notification;
    }

    private Notification savedNotification() {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        return captor.getValue();
    }

    private Pageable searchedPage() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(notificationRepository).search(eq(ME), eq(false), captor.capture());
        return captor.getValue();
    }

    private Jwt token() {
        return Jwt.withTokenValue("sample").header("alg", "RS256").subject("sub-2").build();
    }

    private void assertError(ThrowingCallable work, ErrorCode expected) {
        assertThatThrownBy(work)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }
}
