package com.premis.domain.notification.repository;

/*
 * 1225_백종민_받은 사람별 알림 목록과 안 읽은 수, 모두 읽음 조회 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import com.premis.domain.notification.entity.Notification;
import com.premis.domain.notification.entity.NotificationLinkType;
import com.premis.domain.notification.entity.NotificationType;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class NotificationRepositoryTest {

    private static final long PM = 2L;
    private static final long EXECUTIVE = 7L;

    @Autowired
    private NotificationRepository repository;

    private Notification oldUnread;
    private Notification read;
    private Notification newUnread;

    // PM은 안 읽은 알림 2개와 읽은 알림 1개, 경영진은 안 읽은 알림 1개를 받았다
    @BeforeEach
    void setUp() {
        oldUnread = notification(PM);
        read = notification(PM);
        read.markRead(PM);
        newUnread = notification(PM);
        repository.saveAllAndFlush(List.of(oldUnread, read, newUnread, notification(EXECUTIVE)));
    }

    // 조건이 없으면 내 알림 전체를 최신순으로 준다. 남의 알림은 나오지 않는다
    @Test
    void search_returnsMineNewestFirst_whenNoCondition() {
        assertThat(search(null)).containsExactly(newUnread.getId(), read.getId(), oldUnread.getId());
    }

    // 읽음 조건을 주면 그 상태의 알림만 준다
    @Test
    void search_filtersByRead_whenReadGiven() {
        assertThat(search(false)).containsExactly(newUnread.getId(), oldUnread.getId());
        assertThat(search(true)).containsExactly(read.getId());
    }

    // 모두 읽음은 안 읽은 내 알림만 바꾸고, 남의 알림은 그대로 둔다
    @Test
    void markAllRead_changesMineOnly_whenCalled() {
        assertThat(repository.countByRecipientIdAndReadFalse(PM)).isEqualTo(2);

        assertThat(repository.markAllRead(PM)).isEqualTo(2);

        assertThat(repository.countByRecipientIdAndReadFalse(PM)).isZero();
        assertThat(repository.countByRecipientIdAndReadFalse(EXECUTIVE)).isEqualTo(1);
    }

    private List<Long> search(Boolean isRead) {
        return repository.search(PM, isRead, PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "id")))
                .map(Notification::getId).getContent();
    }

    private Notification notification(long recipientId) {
        return Notification.create(recipientId, NotificationType.APPROVAL_APPROVED,
                "계약 결재가 승인되었습니다.", NotificationLinkType.APPROVAL, 100L);
    }
}
