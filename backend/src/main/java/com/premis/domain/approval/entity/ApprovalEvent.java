package com.premis.domain.approval.entity;



/*
 * 1221_백종민_결재 처리 기록 1건 (app.approval_event)
 */

import java.time.OffsetDateTime;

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
@Table(name = "approval_event", schema = "app")
public class ApprovalEvent {


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "approval_id", nullable = false)
    private Long approvalId;

    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 10)
    private ApprovalAction action;

    @Column(name = "comment", columnDefinition = "TEXT")
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public static ApprovalEvent of(Long approvalId, Long actorId, ApprovalAction action, String comment) {
        ApprovalEvent event = new ApprovalEvent();
        event.approvalId = approvalId;
        event.actorId = actorId;
        event.action = action;
        event.comment = comment;
        event.createdAt = OffsetDateTime.now();
        return event;
    }
}
