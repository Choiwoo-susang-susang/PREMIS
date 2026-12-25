package com.premis.domain.notification.repository;

/*
 * 1225_백종민_내가 받은 알림 목록, 안 읽은 수, 모두 읽음 조회 추가
 */

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.premis.domain.notification.entity.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // read가 null이면 읽은 것과 안 읽은 것을 모두 준다
    @Query("""
            select n from Notification n
            where n.recipientId = :recipientId
              and (:read is null or n.read = :read)
            """)
    Page<Notification> search(@Param("recipientId") Long recipientId, @Param("read") Boolean read, Pageable pageable);

    long countByRecipientIdAndReadFalse(Long recipientId);

    // 한 번에 고치고 고친 건수를 돌려준다
    @Modifying(clearAutomatically = true)
    @Query("update Notification n set n.read = true where n.recipientId = :recipientId and n.read = false")
    int markAllRead(@Param("recipientId") Long recipientId);
}