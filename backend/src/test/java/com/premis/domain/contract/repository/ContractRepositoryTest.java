package com.premis.domain.contract.repository;

/*
 * 1223_김주형_승인 대기 중인 신규 계약과의 기간 겹침 테스트 생성
 */

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.entity.ContractChangeType;
import com.premis.global.config.JpaAuditingConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import(JpaAuditingConfig.class)
class ContractRepositoryTest {

    private static final Long UNIT = 1L;
    private static final Long PM = 2L;
    private static final Long EXECUTIVE = 3L;
    private static final LocalDate START = LocalDate.of(2027, 1, 1);
    private static final LocalDate END = LocalDate.of(2027, 12, 31);

    @Autowired
    private ContractRepository contractRepository;
    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("승인 대기 신규 계약과 하루라도 겹치면 true, 다음 날부터면 false")
    void checksPendingPeriod() {
        submit(ContractChangeType.NEW);

        assertThat(contractRepository.existsPendingOverlap(UNIT, END, END.plusYears(1))).isTrue();
        assertThat(contractRepository.existsPendingOverlap(UNIT, START.minusYears(1), START)).isTrue();
        assertThat(contractRepository.existsPendingOverlap(UNIT, END.plusDays(1), END.plusYears(1))).isFalse();
        assertThat(contractRepository.existsPendingOverlap(UNIT, START.minusYears(1), START.minusDays(1))).isFalse();
    }

    @Test
    @DisplayName("다른 호실의 신규 계약은 겹침으로 보지 않는다")
    void ignoresOtherUnit() {
        submit(ContractChangeType.NEW);

        assertThat(contractRepository.existsPendingOverlap(99L, START, END)).isFalse();
    }

    @Test
    @DisplayName("반려·기각된 신규 계약은 겹침으로 보지 않는다")
    void ignoresClosedApproval() {
        submit(ContractChangeType.NEW).reject(EXECUTIVE, "임대료 확인");
        submit(ContractChangeType.NEW).dismiss(EXECUTIVE, "중복 상신");
        entityManager.flush();

        assertThat(contractRepository.existsPendingOverlap(UNIT, START, END)).isFalse();
    }

    @Test
    @DisplayName("갱신 상신은 신규 계약이 아니므로 겹침으로 보지 않는다")
    void ignoresRenewal() {
        submit(ContractChangeType.RENEWAL);

        assertThat(contractRepository.existsPendingOverlap(UNIT, START, END)).isFalse();
    }

    // 1번 호실에 2027년 1년짜리 결재를 올린다
    private Approval submit(ContractChangeType type) {
        Contract contract = entityManager.persist(new Contract(UNIT, 1L, BigDecimal.valueOf(10_000_000), PM));
        Approval approval = entityManager.persist(
                Approval.submit(ApprovalType.CONTRACT_CHANGE, contract.getId(), PM, EXECUTIVE));
        entityManager.persist(new ContractChangeRequest(approval.getId(), contract.getId(), type,
                START, END, BigDecimal.valueOf(1_000_000), null, null, PM));
        entityManager.flush();
        return approval;
    }
}
