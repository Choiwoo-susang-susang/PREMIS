package com.premis.global.audit;

/*
 * 1223_백종민_감사 로그를 저장하고 대상의 가장 최근 기록을 찾는 저장소 추가
 */

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    Optional<AuditLog> findFirstByTargetTypeAndTargetIdOrderByIdDesc(String targetType, Long targetId);
}