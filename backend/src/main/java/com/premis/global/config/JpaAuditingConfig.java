package com.premis.global.config;

/*
 * 1217_김주형_생성·수정 시각 자동 저장 설정
 */

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

// 새로 등록할 때는 updated_at을 비워 둔다
@Configuration
@EnableJpaAuditing(modifyOnCreate = false)
public class JpaAuditingConfig {
}
