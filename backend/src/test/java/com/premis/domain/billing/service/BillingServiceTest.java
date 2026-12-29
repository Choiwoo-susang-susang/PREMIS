package com.premis.domain.billing.service;

/*
 * 1229_김주형_계약 1건의 월 청구 생성 테스트 생성
 * 1229_김주형_지난달 차액 조정 줄 테스트 추가
 */

import com.premis.domain.accounting.entity.AccountCode;
import com.premis.domain.accounting.entity.AccountType;
import com.premis.domain.accounting.entity.JournalAccount;
import com.premis.domain.accounting.entity.JournalEntry;
import com.premis.domain.accounting.entity.JournalLine;
import com.premis.domain.accounting.repository.JournalEntryRepository;
import com.premis.domain.accounting.service.AccountingService;
import com.premis.domain.billing.entity.Invoice;
import com.premis.domain.billing.entity.InvoiceLine;
import com.premis.domain.billing.entity.InvoiceStatus;
import com.premis.domain.billing.repository.InvoiceLineRepository;
import com.premis.domain.billing.repository.InvoiceRepository;
import com.premis.domain.building.entity.Building;
import com.premis.domain.building.entity.Unit;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.entity.ContractChangeType;
import com.premis.domain.contract.entity.ContractSource;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.entity.ContractTermMgmtItem;
import com.premis.global.config.JpaAuditingConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({BillingService.class, AccountingService.class, JpaAuditingConfig.class})
class BillingServiceTest {

    private static final Long BATCH_RUN = 7L;
    private static final Long CLEANING = 1L;
    private static final Long ELECTRICITY = 2L;
    private static final YearMonth NOVEMBER = YearMonth.of(2026, 11);
    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);
    private static final LocalDate NOVEMBER_START = LocalDate.of(2026, 11, 1);
    private static final LocalDate START = LocalDate.of(2026, 12, 1);
    private static final LocalDate END = LocalDate.of(2027, 12, 31);

    @Autowired
    private BillingService billingService;
    @Autowired
    private InvoiceRepository invoiceRepository;
    @Autowired
    private InvoiceLineRepository invoiceLineRepository;
    @Autowired
    private JournalEntryRepository journalEntryRepository;
    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long unitId;
    private Contract contract;

    @BeforeEach
    void setUp() {
        for (JournalAccount account : JournalAccount.values()) {
            entityManager.persist(new AccountCode(account.getCode(), account.getAccountName(), AccountType.ASSET));
        }
        jdbcTemplate.update("insert into app.owner (id, name, biz_no, is_active, created_at, updated_at) "
                + "values (1, '소유주', '1234567890', true, now(), now())");
        jdbcTemplate.update("insert into app.building (id, owner_id, name, is_active, created_at, updated_at) "
                + "values (1, 1, '가람타워', true, now(), now())");
        jdbcTemplate.update("insert into app.mgmt_fee_item (id, code, name, is_taxable, is_active, created_at) "
                + "values (1, 'CLEANING', '청소비', true, true, now()), (2, 'ELECTRIC', '전기료', false, true, now())");
        Building building = entityManager.find(Building.class, 1L);
        unitId = entityManager.persist(new Unit(building, "201", 2, won(100), won(1_000_000))).getId();
        contract = entityManager.persist(new Contract(unitId, 1L, won(10_000_000), 2L));
    }

    @Test
    @DisplayName("임대료 100만과 관리비 20만이면 부가세를 더해 132만을 청구한다")
    void createsInvoiceWithLines() {
        ContractTerm term = term(START, END, 1_000_000, null, null);
        addMgmt(term, CLEANING, 200_000);

        assertThat(billingService.createInvoice(List.of(term), DECEMBER, BATCH_RUN)).isTrue();

        Invoice invoice = findInvoice();
        assertThat(invoice.getContractId()).isEqualTo(contract.getId());
        assertThat(invoice.getBatchRunId()).isEqualTo(BATCH_RUN);
        assertThat(invoice.getTotalAmount()).isEqualByComparingTo(won(1_320_000));
        List<InvoiceLine> lines = findLines(invoice);
        assertThat(lines).extracting(InvoiceLine::getItemId).containsExactly(null, CLEANING);
        assertThat(lines.get(0).getSupplyAmount()).isEqualByComparingTo(won(1_000_000));
        assertThat(lines.get(1).getVatAmount()).isEqualByComparingTo(won(20_000));
    }

    @Test
    @DisplayName("청구서를 만들면 같은 금액의 전표도 만든다")
    void postsJournal() {
        ContractTerm term = term(START, END, 1_000_000, null, null);
        addMgmt(term, CLEANING, 200_000);

        billingService.createInvoice(List.of(term), DECEMBER, BATCH_RUN);

        Invoice invoice = findInvoice();
        List<JournalEntry> entries = journalEntryRepository.findAll();
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).getInvoiceId()).isEqualTo(invoice.getId());
        assertThat(entries.get(0).getBuildingId()).isEqualTo(1L);
        assertThat(entries.get(0).getLines()).extracting(JournalLine::getDebit)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(won(1_320_000), won(0), won(0), won(0));
        assertThat(entries.get(0).getLines()).extracting(JournalLine::getCredit)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(won(0), won(1_000_000), won(200_000), won(120_000));
    }

    @Test
    @DisplayName("비과세 관리비에는 부가세가 없다")
    void skipsVatOfTaxFreeItem() {
        ContractTerm term = term(START, END, 1_000_000, null, null);
        addMgmt(term, ELECTRICITY, 200_000);

        billingService.createInvoice(List.of(term), DECEMBER, BATCH_RUN);

        assertThat(findInvoice().getTotalAmount()).isEqualByComparingTo(won(1_300_000));
    }

    @Test
    @DisplayName("한 달 내내 렌트프리면 임대료 줄 없이 관리비만 청구한다")
    void billsOnlyMgmtInRentFree() {
        ContractTerm term = term(START, END, 1_000_000, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
        addMgmt(term, CLEANING, 200_000);

        billingService.createInvoice(List.of(term), DECEMBER, BATCH_RUN);

        Invoice invoice = findInvoice();
        assertThat(invoice.getTotalAmount()).isEqualByComparingTo(won(220_000));
        assertThat(findLines(invoice)).extracting(InvoiceLine::getItemId).containsExactly(CLEANING);
    }

    @Test
    @DisplayName("합계가 0원이면 청구서와 전표를 만들지 않는다")
    void skipsZeroTotal() {
        ContractTerm term = term(START, END, 1_000_000, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        assertThat(billingService.createInvoice(List.of(term), DECEMBER, BATCH_RUN)).isFalse();

        assertThat(invoiceRepository.count()).isZero();
        assertThat(journalEntryRepository.count()).isZero();
    }

    @Test
    @DisplayName("월 중간에 갱신하면 두 조건을 한 줄로 더하고 갱신 후 조건을 연결한다")
    void mergesRenewedTerms() {
        ContractTerm before = term(START, LocalDate.of(2026, 12, 15), 3_000_000, null, null);
        ContractTerm after = term(LocalDate.of(2026, 12, 16), END, 3_300_000, null, null);

        billingService.createInvoice(List.of(before, after), DECEMBER, BATCH_RUN);

        Invoice invoice = findInvoice();
        assertThat(invoice.getContractTermId()).isEqualTo(after.getId());
        List<InvoiceLine> lines = findLines(invoice);
        assertThat(lines).hasSize(1);
        assertThat(lines.get(0).getSupplyAmount()).isEqualByComparingTo(won(3_154_838));
    }

    @Test
    @DisplayName("같은 금액으로 월 중간에 갱신하면 한 달치 금액과 같다")
    void keepsWholeAmountOfSameRent() {
        ContractTerm before = term(START, LocalDate.of(2026, 12, 15), 3_000_000, null, null);
        ContractTerm after = term(LocalDate.of(2026, 12, 16), END, 3_000_000, null, null);
        addMgmt(before, CLEANING, 200_000);
        addMgmt(after, CLEANING, 200_000);

        billingService.createInvoice(List.of(before, after), DECEMBER, BATCH_RUN);

        assertThat(findInvoice().getTotalAmount()).isEqualByComparingTo(won(3_520_000));
    }

    @Test
    @DisplayName("갱신이 늦게 승인되면 지난달 차액을 조정 줄로 넣는다")
    void addsAdjustmentOfLateRenewal() {
        ContractTerm after = renewAfterNovemberBilling(3_300_000);

        billingService.createInvoice(List.of(after), DECEMBER, BATCH_RUN);

        Invoice invoice = findInvoice(DECEMBER);
        assertThat(invoice.getTotalAmount()).isEqualByComparingTo(won(3_795_000));
        List<InvoiceLine> lines = findLines(invoice);
        assertThat(lines).extracting(InvoiceLine::isAdjustment).containsExactly(false, true);
        assertThat(lines.get(1).getServiceMonth()).isEqualTo(NOVEMBER_START);
        assertThat(lines.get(1).getSupplyAmount()).isEqualByComparingTo(won(150_000));
        assertThat(lines.get(1).getVatAmount()).isEqualByComparingTo(won(15_000));
    }

    @Test
    @DisplayName("임대료를 내린 갱신이면 조정 줄이 음수다")
    void addsNegativeAdjustment() {
        ContractTerm after = renewAfterNovemberBilling(2_700_000);

        billingService.createInvoice(List.of(after), DECEMBER, BATCH_RUN);

        Invoice invoice = findInvoice(DECEMBER);
        assertThat(invoice.getTotalAmount()).isEqualByComparingTo(won(2_805_000));
        assertThat(findLines(invoice).get(1).getSupplyAmount()).isEqualByComparingTo(won(-150_000));
    }

    @Test
    @DisplayName("한 번 넣은 조정은 다음 달에 되풀이하지 않는다")
    void doesNotRepeatAdjustment() {
        ContractTerm after = renewAfterNovemberBilling(3_300_000);
        billingService.createInvoice(List.of(after), DECEMBER, BATCH_RUN);

        billingService.createInvoice(List.of(after), DECEMBER.plusMonths(1), BATCH_RUN);

        Invoice invoice = findInvoice(DECEMBER.plusMonths(1));
        assertThat(findLines(invoice)).extracting(InvoiceLine::isAdjustment).containsExactly(false);
    }

    @Test
    @DisplayName("신규 계약이 늦게 승인되면 빠진 달 금액을 모두 조정 줄로 넣는다")
    void addsMissedMonthOfNewContract() {
        ContractTerm term = term(NOVEMBER_START, END, 1_000_000, null, null);
        addMgmt(term, CLEANING, 200_000);

        billingService.createInvoice(List.of(term), DECEMBER, BATCH_RUN);

        Invoice invoice = findInvoice(DECEMBER);
        assertThat(invoice.getTotalAmount()).isEqualByComparingTo(won(2_640_000));
        assertThat(findLines(invoice)).extracting(InvoiceLine::isAdjustment)
                .containsExactly(false, false, true, true);
    }

    @Test
    @DisplayName("청구한 적이 없는 이관 계약은 지난달 금액을 청구하지 않는다")
    void ignoresPastOfLegacyContract() {
        ReflectionTestUtils.setField(contract, "source", ContractSource.LEGACY);
        ContractTerm term = term(NOVEMBER_START, END, 1_000_000, null, null);

        billingService.createInvoice(List.of(term), DECEMBER, BATCH_RUN);

        assertThat(findInvoice(DECEMBER).getTotalAmount()).isEqualByComparingTo(won(1_100_000));
    }

    @Test
    @DisplayName("취소한 청구는 이미 청구한 금액으로 세지 않는다")
    void ignoresCancelledInvoice() {
        ContractTerm term = term(NOVEMBER_START, END, 1_000_000, null, null);
        billingService.createInvoice(List.of(term), NOVEMBER, BATCH_RUN);
        ReflectionTestUtils.setField(findInvoice(NOVEMBER), "status", InvoiceStatus.CANCELLED);

        billingService.createInvoice(List.of(term), DECEMBER, BATCH_RUN);

        assertThat(findInvoice(DECEMBER).getTotalAmount()).isEqualByComparingTo(won(2_200_000));
    }

    @Test
    @DisplayName("조정 때문에 합계가 음수면 만들지 않고 다음 달에 뺀다")
    void carriesNegativeTotalToNextMonth() {
        ContractTerm november = term(NOVEMBER_START, LocalDate.of(2026, 11, 30), 3_000_000, null, null);
        ContractTerm later = term(START, END, 1_000_000, null, null);
        billingService.createInvoice(List.of(november), NOVEMBER, BATCH_RUN);
        ReflectionTestUtils.setField(november, "rent", won(1_500_000));

        assertThat(billingService.createInvoice(List.of(later), DECEMBER, BATCH_RUN)).isFalse();
        assertThat(billingService.createInvoice(List.of(later), DECEMBER.plusMonths(1), BATCH_RUN)).isTrue();

        assertThat(findInvoice(DECEMBER.plusMonths(1)).getTotalAmount()).isEqualByComparingTo(won(550_000));
    }

    // 11월에 300만원을 청구한 뒤, 11월 16일부터 임대료가 바뀌는 갱신이 승인된 상황
    private ContractTerm renewAfterNovemberBilling(long newRent) {
        ContractTerm before = term(NOVEMBER_START, END, 3_000_000, null, null);
        billingService.createInvoice(List.of(before), NOVEMBER, BATCH_RUN);
        before.endBefore(LocalDate.of(2026, 11, 16));
        return term(LocalDate.of(2026, 11, 16), END, newRent, null, null);
    }

    private Invoice findInvoice(YearMonth month) {
        entityManager.flush();
        return invoiceRepository.findAll().stream()
                .filter(invoice -> invoice.getBillingMonth().equals(month.atDay(1)))
                .findFirst().orElseThrow();
    }

    private Invoice findInvoice() {
        entityManager.flush();
        entityManager.clear();
        List<Invoice> invoices = invoiceRepository.findAll();
        assertThat(invoices).hasSize(1);
        return invoices.get(0);
    }

    private List<InvoiceLine> findLines(Invoice invoice) {
        return invoiceLineRepository.findByInvoiceIdOrderByIdAsc(invoice.getId());
    }

    private ContractTerm term(LocalDate start, LocalDate end, long rent, LocalDate freeStart, LocalDate freeEnd) {
        ContractChangeRequest change = new ContractChangeRequest(1L, contract.getId(), ContractChangeType.NEW,
                start, end, won(rent), freeStart, freeEnd, 2L);
        return entityManager.persist(ContractTerm.from(change, unitId));
    }

    private void addMgmt(ContractTerm term, Long itemId, long amount) {
        entityManager.persist(new ContractTermMgmtItem(term.getId(), itemId, won(amount)));
    }

    private BigDecimal won(long amount) {
        return BigDecimal.valueOf(amount);
    }
}
