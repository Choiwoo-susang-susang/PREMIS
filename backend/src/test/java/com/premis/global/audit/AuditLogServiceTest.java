package com.premis.global.audit;

/*
 * 1223_백종민_감사 로그가 저장되고 저장할 때 모양 그대로 꺼내지는지 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@ImportAutoConfiguration(JacksonAutoConfiguration.class)
@Import(AuditLogService.class)
class AuditLogServiceTest {

    private record Change(LocalDate date, BigDecimal amount) {
    }

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private TestEntityManager entityManager;

    // 같은 대상에 기록이 여러 개면 가장 나중 것을 저장할 때 모양 그대로 꺼낸다
    @Test
    void findLatestDetail_returnsLastSaved_whenSavedTwice() {
        save(5L, new Change(LocalDate.of(2026, 1, 1), BigDecimal.valueOf(1_000_000)));
        save(5L, new Change(LocalDate.of(2026, 2, 1), BigDecimal.valueOf(1_200_000)));

        assertThat(auditLogService.findLatestDetail("SAMPLE", 5L, Change.class))
                .contains(new Change(LocalDate.of(2026, 2, 1), BigDecimal.valueOf(1_200_000)));
    }

    // 대상 번호나 종류가 다르거나 내용 없이 남긴 기록이면 비어 있다
    @Test
    void findLatestDetail_returnsEmpty_whenNoMatchingDetail() {
        save(5L, new Change(LocalDate.of(2026, 1, 1), BigDecimal.ONE));
        save(6L, null);

        assertThat(auditLogService.findLatestDetail("SAMPLE", 7L, Change.class)).isEmpty();
        assertThat(auditLogService.findLatestDetail("OTHER", 5L, Change.class)).isEmpty();
        assertThat(auditLogService.findLatestDetail("SAMPLE", 6L, Change.class)).isEmpty();
    }

    // DB에서 다시 읽도록 저장한 뒤 메모리를 비운다
    private void save(Long targetId, Change detail) {
        auditLogService.save(7L, "SAMPLE_CHANGE", "SAMPLE", targetId, detail);
        entityManager.flush();
        entityManager.clear();
    }
}
