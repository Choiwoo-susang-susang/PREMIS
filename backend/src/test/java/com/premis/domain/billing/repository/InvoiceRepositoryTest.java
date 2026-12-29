package com.premis.domain.billing.repository;

/*
 * 1229_김주형_청구 저장과 청구 대상 조회 테스트 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.billing.entity.Invoice;
import com.premis.domain.billing.entity.InvoiceLine;
import com.premis.domain.billing.entity.InvoiceLineType;
import com.premis.domain.billing.entity.InvoiceSource;
import com.premis.domain.billing.entity.InvoiceStatus;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.entity.ContractChangeType;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractTermRepository;
import com.premis.global.config.JpaAuditingConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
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
@Import(JpaAuditingConfig.class)
class InvoiceRepositoryTest {

    private static final Long UNIT = 1L;
    private static final Long PM = 2L;
    private static final YearMonth APRIL = YearMonth.of(2027, 4);
    private static final LocalDate START = LocalDate.of(2027, 1, 1);
    private static final LocalDate END = LocalDate.of(2027, 12, 31);

    @Autowired
    private InvoiceRepository invoiceRepository;
    @Autowired
    private InvoiceLineRepository invoiceLineRepository;
    @Autowired
    private ContractTermRepository contractTermRepository;
    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("청구서는 미납으로 시작하고 납부기한은 청구월 말일이다")
    void savesInvoice() {
        Invoice saved = invoiceRepository.save(new Invoice(1L, 2L, APRIL, won(1_320_000), null));
        entityManager.flush();
        entityManager.clear();

        Invoice found = invoiceRepository.findById(saved.getId()).orElseThrow();
        assertThat(found.getBillingMonth()).isEqualTo(LocalDate.of(2027, 4, 1));
        assertThat(found.getDueDate()).isEqualTo(LocalDate.of(2027, 4, 30));
        assertThat(found.getTotalAmount()).isEqualByComparingTo(won(1_320_000));
        assertThat(found.getPaidAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(found.getStatus()).isEqualTo(InvoiceStatus.UNPAID);
        assertThat(found.getSource()).isEqualTo(InvoiceSource.BATCH);
    }

    @Test
    @DisplayName("임대료 줄은 관리비 항목이 비어 있고 관리비 줄은 항목 번호가 있다")
    void savesLines() {
        invoiceLineRepository.save(InvoiceLine.rent(1L, APRIL, won(1_000_000), won(100_000)));
        invoiceLineRepository.save(InvoiceLine.mgmt(1L, 5L, APRIL, won(200_000), won(20_000)));
        entityManager.flush();
        entityManager.clear();

        List<InvoiceLine> lines = invoiceLineRepository.findByInvoiceIdOrderByIdAsc(1L);
        assertThat(lines).extracting(InvoiceLine::getLineType)
                .containsExactly(InvoiceLineType.RENT, InvoiceLineType.MGMT);
        assertThat(lines).extracting(InvoiceLine::getItemId).containsExactly(null, 5L);
        assertThat(lines).extracting(InvoiceLine::getServiceMonth).containsOnly(LocalDate.of(2027, 4, 1));
        assertThat(lines).extracting(InvoiceLine::isAdjustment).containsOnly(false);
    }

    @Test
    @DisplayName("그 달과 하루라도 겹치는 조건만 청구 대상이다")
    void findsOverlappingTerms() {
        ContractTerm endsOnFirstDay = term(approved(), START, LocalDate.of(2027, 4, 1));
        ContractTerm startsOnLastDay = term(approved(), LocalDate.of(2027, 4, 30), END);
        term(approved(), START, LocalDate.of(2027, 3, 31));
        term(approved(), LocalDate.of(2027, 5, 1), END);

        assertThat(findApril()).containsExactly(endsOnFirstDay, startsOnLastDay);
    }

    @Test
    @DisplayName("승인되지 않은 계약은 청구하지 않는다")
    void ignoresNotApproved() {
        term(contract(ApprovalStatus.PENDING), START, END);
        term(contract(ApprovalStatus.REJECTED), START, END);

        assertThat(findApril()).isEmpty();
    }

    @Test
    @DisplayName("그 달에 이미 청구한 계약은 빼고, 다른 달 청구만 있으면 포함한다")
    void ignoresBilledContract() {
        Contract billed = approved();
        term(billed, START, END);
        entityManager.persist(new Invoice(billed.getId(), 1L, APRIL, won(1_100_000), null));

        Contract billedInMarch = approved();
        ContractTerm target = term(billedInMarch, START, END);
        entityManager.persist(new Invoice(billedInMarch.getId(), 1L, APRIL.minusMonths(1), won(1_100_000), null));

        assertThat(findApril()).containsExactly(target);
    }

    @Test
    @DisplayName("취소한 청구만 있으면 다시 청구 대상이 된다")
    void includesCancelledInvoice() {
        Contract contract = approved();
        ContractTerm target = term(contract, START, END);
        Invoice cancelled = new Invoice(contract.getId(), target.getId(), APRIL, won(1_100_000), null);
        ReflectionTestUtils.setField(cancelled, "status", InvoiceStatus.CANCELLED);
        entityManager.persist(cancelled);

        assertThat(findApril()).containsExactly(target);
    }

    @Test
    @DisplayName("월 중간에 갱신한 계약은 두 조건이 시작일 순서로 나온다")
    void findsBothTermsOfRenewal() {
        Contract contract = approved();
        ContractTerm after = term(contract, LocalDate.of(2027, 4, 16), END);
        ContractTerm before = term(contract, START, LocalDate.of(2027, 4, 15));

        assertThat(findApril()).containsExactly(before, after);
    }

    private List<ContractTerm> findApril() {
        entityManager.flush();
        return contractTermRepository.findBillable(APRIL.atDay(1), APRIL.atEndOfMonth());
    }

    private Contract approved() {
        return contract(ApprovalStatus.APPROVED);
    }

    private Contract contract(ApprovalStatus status) {
        Contract contract = new Contract(UNIT, 1L, won(10_000_000), PM);
        contract.changeApprovalStatus(status);
        return entityManager.persist(contract);
    }

    private ContractTerm term(Contract contract, LocalDate start, LocalDate end) {
        ContractChangeRequest change = new ContractChangeRequest(1L, contract.getId(), ContractChangeType.NEW,
                start, end, won(1_000_000), null, null, PM);
        return entityManager.persist(ContractTerm.from(change, UNIT));
    }

    private BigDecimal won(long amount) {
        return BigDecimal.valueOf(amount);
    }
}
