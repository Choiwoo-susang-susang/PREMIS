package com.premis.domain.accounting.repository;

/*
 * 1224_이관용_전표 검색 조건 테스트 생성
 */

import com.premis.domain.accounting.entity.JournalEntry;
import com.premis.domain.accounting.entity.JournalEntryStatus;
import com.premis.domain.accounting.entity.JournalEntryType;
import com.premis.global.config.JpaAuditingConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import com.premis.domain.accounting.entity.AccountCode;
import com.premis.domain.accounting.entity.AccountType;
import jakarta.persistence.EntityManager;
import org.hibernate.Hibernate;
import java.math.BigDecimal;
import java.util.List;




@DataJpaTest(properties = "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true")
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class)
public class JournalEntryRepositoryTest {

    private static final YearMonth NOVEMBER = YearMonth.of(2026, 11);

    @Autowired
    private JournalEntryRepository journalEntryRepository;

    @Autowired
    private AccountCodeRepository accountCodeRepository;
    @Autowired
    private EntityManager entityManager;


    private JournalEntry charge;
    private JournalEntry receipt;
    private JournalEntry expense;

    @BeforeEach
    void setUp() {
        charge = journalEntryRepository.save(
                JournalEntry.charge(26L, 1L, NOVEMBER, LocalDate.of(2026, 11, 1)));
        receipt = journalEntryRepository.save(
                JournalEntry.receipt(8L, 1L, NOVEMBER, LocalDate.of(2026, 11, 30)));
        expense = journalEntryRepository.save(
                JournalEntry.expense(35L, 2L, NOVEMBER, LocalDate.of(2026, 11, 1)));
        // 조회 기간 밖의 전표
        journalEntryRepository.save(
                JournalEntry.receipt(9L, 1L, NOVEMBER, LocalDate.of(2026, 12, 1)));
    }

    // 기간은 항상 11월로 두고 나머지 조건만 바꿔 가며 찾는다
    private Page<JournalEntry> search(Long buildingId, JournalEntryType entryType,
                                      JournalEntryStatus status, int page, int size) {
        return journalEntryRepository.search(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
                buildingId, entryType, status, PageRequest.of(page, size));
    }

    @Test
    @DisplayName("기간 안의 전표를 최근 날짜부터 찾는다")
    void searchesByPeriod() {
        // when
        Page<JournalEntry> result = search(null, null, null, 0, 20);

        // then
        assertThat(result.getContent()).containsExactly(receipt, expense, charge);
    }

    @Test
    @DisplayName("건물·종류·상태를 고르면 그 전표만 찾는다")
    void searchesByCondition() {
        assertThat(search(1L, null, null, 0, 20).getContent()).containsExactly(receipt, charge);
        assertThat(search(null, JournalEntryType.EXPENSE, null, 0, 20).getContent()).containsExactly(expense);
        assertThat(search(1L, JournalEntryType.CHARGE, null, 0, 20).getContent()).containsExactly(charge);
        assertThat(search(null, null, JournalEntryStatus.CANCELLED, 0, 20).getContent()).isEmpty();
    }

    @Test
    @DisplayName("한 페이지에 2개씩 보면 두 번째 페이지에 나머지 1개가 나온다")
    void searchesByPage() {
        // when
        Page<JournalEntry> result = search(null, null, null, 1, 2);

        // then
        assertThat(result.getContent()).containsExactly(charge);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);
    }

    @Test
    @DisplayName("전표를 분개줄과 계정까지 한 번에 가져온다")
    void findsWithLines() {
        // given
        AccountCode bankDeposit = accountCodeRepository.save(
                new AccountCode("103", "보통예금", AccountType.ASSET));
        AccountCode receivable = accountCodeRepository.save(
                new AccountCode("120", "미수금", AccountType.ASSET));
        receipt.debit(bankDeposit, new BigDecimal("4749200"));
        receipt.credit(receivable, new BigDecimal("4749200"));
        entityManager.flush();
        entityManager.clear();

        // when
        List<JournalEntry> result = journalEntryRepository.findWithLines(List.of(receipt.getId()));

        // then
        assertThat(result).hasSize(1);
        JournalEntry entry = result.getFirst();
        assertThat(Hibernate.isInitialized(entry.getLines())).as("분개줄을 함께 가져왔는지").isTrue();
        assertThat(entry.getLines()).hasSize(2);
        assertThat(Hibernate.isInitialized(entry.getLines().getFirst().getAccount()))
                .as("계정을 함께 가져왔는지").isTrue();
    }

}
