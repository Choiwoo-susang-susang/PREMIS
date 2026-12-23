package com.premis.global.audit;

/*
 * 1223_백종민_바뀐 내용을 감사 로그로 남기고 다시 꺼내는 서비스 추가
 */

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.ObjectMapper;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public AuditLogService(AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    // detail에는 record를 그대로 넘긴다. 부른 쪽이 실패하면 이 기록도 함께 취소된다
    @Transactional
    public void save(Long userId, String action, String targetType, Long targetId, Object detail) {
        auditLogRepository.save(new AuditLog(userId, action, targetType, targetId, toJson(detail)));
    }

    // 대상의 가장 최근 기록을 저장할 때 쓴 record 모양으로 돌려준다
    @Transactional(readOnly = true)
    public <T> Optional<T> findLatestDetail(String targetType, Long targetId, Class<T> detailType) {
        return auditLogRepository.findFirstByTargetTypeAndTargetIdOrderByIdDesc(targetType, targetId)
                .map(AuditLog::getDetail)
                .map(json -> fromJson(json, detailType));
    }

    private String toJson(Object detail) {
        return detail == null ? null : objectMapper.writeValueAsString(detail);
    }

    private <T> T fromJson(String json, Class<T> detailType) {
        return objectMapper.readValue(json, detailType);
    }
}