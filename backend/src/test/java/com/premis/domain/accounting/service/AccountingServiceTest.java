package com.premis.domain.accounting.service;

/*
 * 1223_이관용_청구 전표 자동 분개 테스트 생성
 */

import com.premis.domain.accounting.dto.ChargeJournalRequest;
import com.premis.domain.accounting.entity.AccountCode;
import com.premis.domain.accounting.entity.AccountType;
import com.premis.domain.accounting.entity.JournalAccount;
import com.premis.domain.accounting.entity.JournalEntry;
import com.premis.domain.accounting.entity.JournalLine;
import com.premis.domain.accounting.repository.AccountCodeRepository;
import com.premis.domain.accounting.repository.JournalEntryRepository;
import com.premis.global.config.JpaAuditingConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.premis.domain.accounting.entity.JournalEntryType;
import java.time.LocalDate;
import com.premis.domain.accounting.dto.JournalEntryListResponse;
import com.premis.domain.accounting.dto.JournalEntryResponse;
import com.premis.domain.accounting.entity.JournalEntryStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import com.premis.domain.accounting.dto.JournalEntryDetailResponse;





@DataJpaTest(properties = "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true")
@ActiveProfiles("test")
@Import({AccountingService.class, JpaAuditingConfig.class})

public class AccountingServiceTest {

    @Autowired
    private AccountingService accountingService;
    @Autowired
    private AccountCodeRepository accountCodeRepository;
    @Autowired
    private JournalEntryRepository journalEntryRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbcTemplate;


    @BeforeEach
    void setUp() {
        // 분개는 코드로 찾으므로 종류는 테스트용 값이다
        for (JournalAccount account : JournalAccount.values()) {
            accountCodeRepository.save(
                    new AccountCode(account.getCode(), account.getAccountName(), AccountType.ASSET));
        }
    }

    private ChargeJournalRequest charge(String total, String rent, String mgmt, String vat) {
        return new ChargeJournalRequest(26L, 1L, YearMonth.of(2026, 11),
                new BigDecimal(total), new BigDecimal(rent), new BigDecimal(mgmt), new BigDecimal(vat));
    }

    // 메모리에 남은 객체가 아니라 DB에 저장된 값을 다시 읽는다
    private JournalEntry findFromDb(Long entryId) {
        entityManager.flush();
        entityManager.clear();
        return journalEntryRepository.findById(entryId).orElseThrow();
    }

    private void assertLine(JournalLine line, String accountName, String debit, String credit) {
        assertThat(line.getAccount().getName()).as("계정과목 위치").isEqualTo(accountName);
        assertThat(line.getDebit()).as(accountName + " 차변 금액").isEqualByComparingTo(debit);
        assertThat(line.getCredit()).as(accountName + " 대변 금액").isEqualByComparingTo(credit);
    }

    // 목록에 건물 이름이 나오는지 보려고 가람타워를 1번 건물로 넣는다
    private void insertBuilding() {
        jdbcTemplate.update("insert into app.owner (id, name, biz_no, is_active, created_at, updated_at) "
                + "values (1, '소유주', '1234567890', true, now(), now())");
        jdbcTemplate.update("insert into app.building (id, owner_id, name, is_active, created_at, updated_at) "
                + "values (1, 1, '가람타워', true, now(), now())");
    }

    // 전표 일자는 저장한 날이라 언제 실행해도 들어가도록 기간을 넓게 잡는다
    private JournalEntryListResponse getEntries(JournalEntryStatus status, int size) {
        entityManager.flush();
        entityManager.clear();
        return accountingService.getJournalEntries(LocalDate.of(2026, 1, 1), LocalDate.of(2099, 12, 31),
                null, null, status,null,null, 0, size);
    }

    // 모든 전표 중 고른 계정이나 전표번호에 맞는 것만 찾는다
    private JournalEntryListResponse findEntries(String accountCode, String entryNo) {
        entityManager.flush();
        entityManager.clear();
        return accountingService.getJournalEntries(LocalDate.of(2026, 1, 1), LocalDate.of(2099, 12, 31),
                null, null, null, accountCode, entryNo, 0, 20);
    }




    @Test
    @DisplayName("청구하면 미수금과 임대수익·관리비수익·부가세예수금으로 나눈다")
    void postsCharge() {
        // given
        ChargeJournalRequest request = charge("4615000", "3710000", "501000", "404000");

        // when
        Long entryId = accountingService.postCharge(request);

        // then
        JournalEntry entry = findFromDb(entryId);
        assertThat(entry.getInvoiceId()).isEqualTo(26L);
        assertThat(entry.getSourceId()).isEqualTo(26L);
        assertThat(entry.getLines()).hasSize(4);
        assertLine(entry.getLines().get(0), "미수금", "4615000", "0");
        assertLine(entry.getLines().get(1), "임대수익", "0", "3710000");
        assertLine(entry.getLines().get(2), "관리비수익", "0", "501000");
        assertLine(entry.getLines().get(3), "부가세예수금", "0", "404000");
    }

    @Test
    @DisplayName("렌트프리라 임대료가 0원이면 임대수익 줄을 만들지 않는다")
    void skipsZeroLine() {
        // given
        ChargeJournalRequest request = charge("534000", "0", "501000", "33000");

        // when
        Long entryId = accountingService.postCharge(request);

        // then
        JournalEntry entry = findFromDb(entryId);
        assertThat(entry.getLines()).hasSize(3);
        assertLine(entry.getLines().get(0), "미수금", "534000", "0");
        assertLine(entry.getLines().get(1), "관리비수익", "0", "501000");
        assertLine(entry.getLines().get(2), "부가세예수금", "0", "33000");
    }

    @Test
    @DisplayName("차변과 대변이 다르면 전표를 저장하지 않는다")
    void rejectsUnbalancedCharge() {
        // given
        ChargeJournalRequest request = charge("4615000", "3710000", "501000", "0");

        // when & then
        assertThatThrownBy(() -> accountingService.postCharge(request))
                .isInstanceOf(BusinessException.class)
                .hasMessage(ErrorCode.JOURNAL_NOT_BALANCED.getMessage());
        assertThat(journalEntryRepository.count()).isZero();
    }

    @Test
    @DisplayName("입금 전표는 차변에 보통예금, 대변에 미수금을 적는다")
    void postsReceipt() {
        // given
        LocalDate depositDate = LocalDate.of(2026, 11, 13);
        BigDecimal amount = new BigDecimal("4749200");

        // when
        Long entryId = accountingService.postReceipt(8L, 1L, depositDate, amount);

        // then
        JournalEntry entry = findFromDb(entryId);
        assertThat(entry.getEntryType()).isEqualTo(JournalEntryType.RECEIPT);
        assertThat(entry.getAllocationId()).isEqualTo(8L);
        assertThat(entry.getSourceId()).isEqualTo(8L);
        assertThat(entry.getEntryNo()).isEqualTo("JE-202611-%06d".formatted(entryId));
        assertThat(entry.getBuildingId()).isEqualTo(1L);
        assertThat(entry.getAccountingMonth()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(entry.getLines()).hasSize(2);
        assertLine(entry.getLines().get(0), "보통예금", "4749200", "0");
        assertLine(entry.getLines().get(1), "미수금", "0", "4749200");
    }

    @Test
    @DisplayName("입금액이 0원이면 전표를 만들지 않는다")
    void rejectsZeroReceipt() {
        // given
        LocalDate depositDate = LocalDate.of(2026, 11, 13);

        // when & then
        assertThatThrownBy(() -> accountingService.postReceipt(8L, 1L, depositDate, BigDecimal.ZERO))
                .isInstanceOf(BusinessException.class)
                .hasMessage(ErrorCode.INVALID_JOURNAL_AMOUNT.getMessage());
        assertThat(journalEntryRepository.count()).isZero();
    }

    @Test
    @DisplayName("임대인 지급액 전표는 차변에 지급임차료, 대변에 미지급금을 적는다")
    void postsLeasePayment() {
        // given
        YearMonth expenseMonth = YearMonth.of(2026, 11);
        BigDecimal amount = new BigDecimal("32200000");

        // when
        Long entryId = accountingService.postLeasePayment(34L, 1L, expenseMonth, amount);

        // then
        JournalEntry entry = findFromDb(entryId);
        assertThat(entry.getEntryType()).isEqualTo(JournalEntryType.EXPENSE);
        assertThat(entry.getExpenseEntryId()).isEqualTo(34L);
        assertThat(entry.getSourceId()).isEqualTo(34L);
        assertThat(entry.getBuildingId()).isEqualTo(1L);
        assertThat(entry.getAccountingMonth()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(entry.getLines()).hasSize(2);
        assertLine(entry.getLines().get(0), "지급임차료", "32200000", "0");
        assertLine(entry.getLines().get(1), "미지급금", "0", "32200000");
    }


    @Test
    @DisplayName("전표 목록은 한 페이지만 보여 주고 합계는 전체 전표를 더한다")
    void getsJournalEntries() {
        // given
        insertBuilding();
        accountingService.postCharge(charge("4615000", "3710000", "501000", "404000"));
        Long receiptId = accountingService.postReceipt(
                8L, 1L, LocalDate.of(2026, 11, 13), new BigDecimal("4749200"));

        // when
        JournalEntryListResponse result = getEntries(null, 1);

        // then
        assertThat(result.content()).hasSize(1);
        JournalEntryResponse receipt = result.content().getFirst();
        assertThat(receipt.id()).isEqualTo(receiptId);
        assertThat(receipt.accounts()).isEqualTo("보통예금 / 미수금");
        assertThat(receipt.buildingName()).isEqualTo("가람타워");
        assertThat(receipt.amount()).isEqualByComparingTo("4749200");
        assertThat(receipt.sourceLabel()).isEqualTo("입금");
        assertThat(result.totalElements()).isEqualTo(2);
        assertThat(result.totalDebit()).isEqualByComparingTo("9364200");
        assertThat(result.totalCredit()).isEqualByComparingTo("9364200");
    }

    @Test
    @DisplayName("취소 전표는 목록에 보이지만 합계에는 넣지 않는다")
    void excludesCancelledFromTotal() {
        // given
        accountingService.postCharge(charge("4615000", "3710000", "501000", "404000"));
        Long receiptId = accountingService.postReceipt(
                8L, 1L, LocalDate.of(2026, 11, 13), new BigDecimal("4749200"));
        entityManager.flush();
        jdbcTemplate.update("update app.journal_entry set status = 'CANCELLED' where id = ?", receiptId);

        // when
        JournalEntryListResponse all = getEntries(null, 20);
        JournalEntryListResponse cancelled = getEntries(JournalEntryStatus.CANCELLED, 20);

        // then
        assertThat(all.content()).hasSize(2);
        assertThat(all.totalDebit()).isEqualByComparingTo("4615000");
        assertThat(cancelled.content()).hasSize(1);
        assertThat(cancelled.totalDebit()).isEqualByComparingTo("4749200");
    }

    @Test
    @DisplayName("시작일이 종료일보다 늦으면 조회하지 않는다")
    void rejectsReversedPeriod() {
        // given
        LocalDate from = LocalDate.of(2026, 11, 30);
        LocalDate to = LocalDate.of(2026, 11, 1);

        // when & then
        assertThatThrownBy(() -> accountingService.getJournalEntries(from, to, null, null, null, null,null,0, 20))
                .isInstanceOf(BusinessException.class)
                .hasMessage(ErrorCode.INVALID_INPUT.getMessage());
    }

    @Test
    @DisplayName("계정을 고르면 그 계정이 있는 전표의 전체 금액을 더한다")
    void searchesByAccount() {
        // given
        Long chargeId = accountingService.postCharge(charge("4615000", "3710000", "501000", "404000"));
        accountingService.postReceipt(8L, 1L, LocalDate.of(2026, 11, 13), new BigDecimal("4749200"));

        // when
        JournalEntryListResponse result = findEntries("402", null);

        // then
        assertThat(result.content()).hasSize(1);
        assertThat(result.content().getFirst().id()).isEqualTo(chargeId);
        assertThat(result.totalDebit()).isEqualByComparingTo("4615000");
        assertThat(result.totalCredit()).isEqualByComparingTo("4615000");
    }

    @Test
    @DisplayName("전표번호로 찾으면 그 전표만 나온다")
    void searchesByEntryNo() {
        // given
        accountingService.postCharge(charge("4615000", "3710000", "501000", "404000"));
        Long receiptId = accountingService.postReceipt(
                8L, 1L, LocalDate.of(2026, 11, 13), new BigDecimal("4749200"));

        // when
        JournalEntryListResponse result = findEntries(null, "je-202611-%06d".formatted(receiptId));

        // then
        assertThat(result.content()).hasSize(1);
        assertThat(result.content().getFirst().id()).isEqualTo(receiptId);
        assertThat(result.totalDebit()).isEqualByComparingTo("4749200");
    }

    @Test
    @DisplayName("전표번호 모양이 아니면 조회하지 않는다")
    void rejectsInvalidEntryNo() {
        assertThatThrownBy(() -> findEntries(null, "82번"))
                .isInstanceOf(BusinessException.class)
                .hasMessage(ErrorCode.INVALID_INPUT.getMessage());
    }

    @Test
    @DisplayName("전표를 고르면 분개줄을 적은 순서대로 보여 준다")
    void getsJournalEntry() {
        // given
        insertBuilding();
        Long chargeId = accountingService.postCharge(charge("4615000", "3710000", "501000", "404000"));
        entityManager.flush();
        entityManager.clear();

        // when
        JournalEntryDetailResponse result = accountingService.getJournalEntry(chargeId);

        // then
        assertThat(result.entry().id()).isEqualTo(chargeId);
        assertThat(result.entry().buildingName()).isEqualTo("가람타워");
        assertThat(result.lines()).extracting(JournalEntryDetailResponse.Line::accountCode)
                .containsExactly("120", "401", "402", "255");
        assertThat(result.lines().get(0).debit()).isEqualByComparingTo("4615000");
        assertThat(result.lines().get(1).credit()).isEqualByComparingTo("3710000");
        assertThat(result.lines().get(2).credit()).isEqualByComparingTo("501000");
        assertThat(result.lines().get(3).credit()).isEqualByComparingTo("404000");
    }

    @Test
    @DisplayName("없는 전표를 고르면 찾을 수 없다고 알린다")
    void rejectsUnknownEntry() {
        assertThatThrownBy(() -> accountingService.getJournalEntry(999999L))
                .isInstanceOf(BusinessException.class)
                .hasMessage(ErrorCode.JOURNAL_ENTRY_NOT_FOUND.getMessage());
    }




}
