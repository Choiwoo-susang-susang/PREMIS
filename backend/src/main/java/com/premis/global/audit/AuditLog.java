package com.premis.global.audit;

/*
 * 1223_백종민_누가 무엇을 어떻게 바꿨는지 저장하는 엔티티 추가
 */

import java.time.OffsetDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "audit_log", schema = "app")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", updatable = false)
    private Long userId;

    @Column(nullable = false, updatable = false, length = 50)
    private String action;

    @Column(name = "target_type", updatable = false, length = 50)
    private String targetType;

    @Column(name = "target_id", updatable = false)
    private Long targetId;

    // 바뀐 내용. JSON 글자를 DB의 JSONB 칸에 그대로 넣는다
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(updatable = false)
    private String detail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public AuditLog(Long userId, String action, String targetType, Long targetId, String detail) {
        this.userId = userId;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.detail = detail;
        this.createdAt = OffsetDateTime.now();
    }
}