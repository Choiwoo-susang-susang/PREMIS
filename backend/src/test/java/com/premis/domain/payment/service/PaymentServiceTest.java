package com.premis.domain.payment.service;

/*
 * 1230_백종민_입금 목록의 잔액과 미매칭 사유, 연결할 청구를 찾는 조건을 확인하는 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.premis.domain.billing.dto.UnpaidInvoiceResponse;
import com.premis.domain.billing.entity.InvoiceStatus;
import com.premis.domain.payment.dto.BankDepositResponse;
import com.premis.domain.payment.dto.BankDepositSearchCondition;
import com.premis.domain.payment.dto.PaymentCandidateCondition;
import com.premis.domain.payment.dto.UnmatchedReason;
import com.premis.domain.payment.entity.DepositMatchStatus;
import com.premis.global.common.PageResponse;
import com.premis.global.config.JpaAuditingConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({JpaAuditingConfig.class, PaymentService.class})
class PaymentServiceTest {

    // 강남빌딩 302호 가나상사, 서초빌딩 501호 다라상사
    private static final long GANGNAM = 1L;
    private static final long SEOCHO = 2L;
    private static final String GANGNAM_ACCOUNT = "900100000001";
    private static final String SEOCHO_ACCOUNT = "900100000002";

    // 입금 번호. 숫자가 클수록 나중에 들어온 것이다
    private static final long MATCHED = 1L;
    private static final long NO_ACCOUNT = 2L;
    private static final long UNKNOWN_ACCOUNT = 3L;
    private static final long REFUNDED = 4L;
    private static final long REFUND = 5L;

    // 청구 번호
    private static final long GANGNAM_NOV = 1L;
    private static final long GANGNAM_DEC = 2L;
    private static final long SEOCHO_OCT = 3L;
    private static final long SEOCHO_PAID = 4L;
    private static final long SEOCHO_CANCELLED = 5L;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        saveContracts();
        saveInvoices();
        saveDeposits();
    }

    // 조건이 없으면 환불까지 모두, 입금일이 늦은 것부터 나온다
    @Test
    void getDeposits_returnsNewestFirst_whenNoCondition() {
        assertThat(depositIds(status(null)))
                .containsExactly(REFUND, REFUNDED, UNKNOWN_ACCOUNT, NO_ACCOUNT, MATCHED);
    }

    // 매칭된 입금은 찾은 계약의 건물·호실·상호가 함께 나오고 미매칭 사유는 없다
    @Test
    void getDeposits_returnsContract_whenMatched() {
        BankDepositResponse deposit = deposit(MATCHED);

        assertThat(deposit.matchedContractId()).isEqualTo(GANGNAM);
        assertThat(deposit.buildingName()).isEqualTo("강남빌딩");
        assertThat(deposit.unitNo()).isEqualTo("302");
        assertThat(deposit.companyName()).isEqualTo("가나상사");
        assertThat(deposit.unmatchedReason()).isNull();
    }

    // 잔액은 입금액에서 유효한 배분만 뺀다. 취소한 배분은 빼지 않는다
    @Test
    void getDeposits_subtractsActiveAllocationsOnly_whenOneCancelled() {
        assertThat(deposit(MATCHED).balance()).isEqualByComparingTo("300000");
        assertThat(deposit(NO_ACCOUNT).balance()).isEqualByComparingTo("500000");
    }

    // 환불한 금액은 원래 입금의 잔액에서 빠지고, 환불 자신의 잔액은 0이다
    @Test
    void getDeposits_reducesOriginalBalance_whenRefunded() {
        assertThat(deposit(REFUNDED).balance()).isEqualByComparingTo("150000");
        assertThat(deposit(REFUND).balance()).isEqualByComparingTo("0");
        assertThat(deposit(REFUND).refundOfId()).isEqualTo(REFUNDED);
        assertThat(deposit(REFUND).unmatchedReason()).isNull();
    }

    // 미매칭 사유는 번호가 없는 것과 맞는 계약이 없는 것으로 나뉜다
    @Test
    void getDeposits_returnsReason_whenUnmatched() {
        assertThat(deposit(NO_ACCOUNT).unmatchedReason()).isEqualTo(UnmatchedReason.NO_VIRTUAL_ACCOUNT);
        assertThat(deposit(UNKNOWN_ACCOUNT).unmatchedReason()).isEqualTo(UnmatchedReason.UNKNOWN_VIRTUAL_ACCOUNT);
        assertThat(deposit(UNKNOWN_ACCOUNT).buildingName()).isNull();
    }

    // 매칭 상태를 고르면 그 상태만 나오고, 매칭할 대상이 아닌 환불은 빠진다
    @Test
    void getDeposits_excludesRefund_whenStatusGiven() {
        assertThat(depositIds(status(DepositMatchStatus.UNMATCHED)))
                .containsExactly(REFUNDED, UNKNOWN_ACCOUNT, NO_ACCOUNT);
        assertThat(depositIds(status(DepositMatchStatus.AUTO))).containsExactly(MATCHED);
    }

    // 가상계좌번호는 줄표를 넣어 적어도 찾고, 빈 칸이면 조건으로 보지 않는다
    @Test
    void getDeposits_ignoresHyphen_whenAccountGiven() {
        assertThat(depositIds(account("9001-0000-0001"))).containsExactly(MATCHED);
        assertThat(depositIds(account(" "))).hasSize(5);
    }

    // 기간은 시작일과 종료일을 모두 포함하고, 업로드 번호로도 찾는다
    @Test
    void getDeposits_includesBothEnds_whenPeriodGiven() {
        LocalDate second = LocalDate.of(2026, 12, 2);
        LocalDate third = LocalDate.of(2026, 12, 3);

        assertThat(depositIds(period(second, third))).containsExactly(UNKNOWN_ACCOUNT, NO_ACCOUNT);
        assertThat(depositIds(period(null, second))).containsExactly(NO_ACCOUNT, MATCHED);
        assertThat(depositIds(new BankDepositSearchCondition(null, null, null, null, 7L))).containsExactly(MATCHED);
    }

    // 시작일이 종료일보다 늦거나 쪽 번호가 음수면 막는다
    @Test
    void getDeposits_throwsInvalidInput_whenSearchWrong() {
        LocalDate day = LocalDate.of(2026, 12, 2);

        assertError(ErrorCode.INVALID_INPUT, () -> paymentService.getDeposits(period(day, day.minusDays(1)), 0));
        assertError(ErrorCode.INVALID_INPUT, () -> paymentService.getDeposits(status(null), -1));
    }

    // 한 쪽에 20건씩 나오고 전체 건수를 함께 준다
    @Test
    void getDeposits_returnsSecondPage_whenOver20() {
        for (long id = 101; id <= 118; id++) {
            saveDeposit(id, LocalDate.of(2026, 11, 1), null, null, 1000, "UNMATCHED", null);
        }

        PageResponse<BankDepositResponse> second = paymentService.getDeposits(status(null), 1);

        assertThat(second.content()).hasSize(3);
        assertThat(second.totalElements()).isEqualTo(23);
        assertThat(second.totalPages()).isEqualTo(2);
    }

    // 조건이 없고 찾은 계약이 있으면 그 계약의 청구만 나온다
    @Test
    void getCandidates_returnsContractInvoices_whenContractFound() {
        assertThat(candidateIds(MATCHED, candidate(null, null, null, null)))
                .containsExactly(GANGNAM_NOV, GANGNAM_DEC);
    }

    // 찾은 계약이 없으면 완납·취소를 뺀 청구가 오래된 달부터 모두 나온다
    @Test
    void getCandidates_returnsAllUnpaidOldestFirst_whenContractMissing() {
        assertThat(candidateIds(NO_ACCOUNT, candidate("", null, " ", "")))
                .containsExactly(SEOCHO_OCT, GANGNAM_NOV, GANGNAM_DEC);
    }

    // 후보마다 청구월과 남은 금액이 나온다
    @Test
    void getCandidates_returnsUnpaidAmount_whenPartiallyPaid() {
        UnpaidInvoiceResponse invoice = paymentService
                .getCandidates(MATCHED, candidate(null, null, null, null)).getFirst();

        assertThat(invoice.billingMonth()).isEqualTo(YearMonth.of(2026, 11));
        assertThat(invoice.dueDate()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(invoice.unpaidAmount()).isEqualByComparingTo("400000");
        assertThat(invoice.status()).isEqualTo(InvoiceStatus.PARTIAL);
        assertThat(invoice.virtualAccountNo()).isEqualTo(GANGNAM_ACCOUNT);
    }

    // 조건을 주면 입금에서 찾은 계약과 상관없이 그 조건으로 찾는다
    @Test
    void getCandidates_usesCondition_whenGiven() {
        assertThat(candidateIds(MATCHED, candidate("9001-0000-0002", null, null, null))).containsExactly(SEOCHO_OCT);
        assertThat(candidateIds(MATCHED, candidate(null, SEOCHO, null, null))).containsExactly(SEOCHO_OCT);
        assertThat(candidateIds(MATCHED, candidate(null, null, "501", null))).containsExactly(SEOCHO_OCT);
        assertThat(candidateIds(MATCHED, candidate(null, null, null, "다라"))).containsExactly(SEOCHO_OCT);
        assertThat(candidateIds(MATCHED, candidate(null, GANGNAM, "501", null))).isEmpty();
    }

    // 없는 입금이면 막는다
    @Test
    void getCandidates_throwsNotFound_whenDepositMissing() {
        assertError(ErrorCode.DEPOSIT_NOT_FOUND,
                () -> paymentService.getCandidates(999L, candidate(null, null, null, null)));
    }

    private void saveContracts() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (1, 1, '강남빌딩', true, now()), (2, 1, '서초빌딩', true, now())");
        jdbc.update("insert into app.unit(id, building_id, unit_no, floor, area, target_rent, is_active, created_at) "
                + "values (1, 1, '302', 3, 66, 0, true, now()), (2, 2, '501', 5, 66, 0, true, now())");
        jdbc.update("insert into app.tenant(id, tenant_code, company_name, is_active, created_at) "
                + "values (1, 'T00001', '가나상사', true, now()), (2, 'T00002', '다라상사', true, now())");
        saveContract(GANGNAM, GANGNAM_ACCOUNT);
        saveContract(SEOCHO, SEOCHO_ACCOUNT);
    }

    // 계약 번호와 같은 번호의 호실·임차인으로 만든다
    private void saveContract(long id, String virtualAccountNo) {
        jdbc.update("insert into app.contract(id, unit_id, tenant_id, approval_status, deposit, source, "
                        + "renewal_status, virtual_account_no, created_at) "
                        + "values (?, ?, ?, 'APPROVED', 10000000, 'MANUAL', 'NONE', ?, now())",
                id, id, id, virtualAccountNo);
    }

    private void saveInvoices() {
        saveInvoice(GANGNAM_NOV, GANGNAM, YearMonth.of(2026, 11), 700_000, "PARTIAL");
        saveInvoice(GANGNAM_DEC, GANGNAM, YearMonth.of(2026, 12), 0, "UNPAID");
        saveInvoice(SEOCHO_OCT, SEOCHO, YearMonth.of(2026, 10), 0, "UNPAID");
        saveInvoice(SEOCHO_PAID, SEOCHO, YearMonth.of(2026, 9), 1_100_000, "PAID");
        saveInvoice(SEOCHO_CANCELLED, SEOCHO, YearMonth.of(2026, 8), 0, "CANCELLED");
    }

    // 청구 금액은 모두 110만 원이다
    private void saveInvoice(long id, long contractId, YearMonth month, int paid, String status) {
        jdbc.update("insert into app.invoice(id, contract_id, contract_term_id, billing_month, due_date, "
                        + "total_amount, paid_amount, status, source, created_at) "
                        + "values (?, ?, 1, ?, ?, 1100000, ?, ?, 'BATCH', now())",
                id, contractId, month.atDay(1), month.atEndOfMonth(), paid, status);
    }

    // 100만 원 입금은 70만 원만 쓰고 20만 원은 취소했다. 20만 원 입금에서는 5만 원을 돌려줬다
    private void saveDeposits() {
        saveDeposit(MATCHED, LocalDate.of(2026, 12, 1), GANGNAM_ACCOUNT, GANGNAM, 1_000_000, "AUTO", null);
        saveDeposit(NO_ACCOUNT, LocalDate.of(2026, 12, 2), null, null, 500_000, "UNMATCHED", null);
        saveDeposit(UNKNOWN_ACCOUNT, LocalDate.of(2026, 12, 3), "900100009999", null, 300_000, "UNMATCHED", null);
        saveDeposit(REFUNDED, LocalDate.of(2026, 12, 4), null, null, 200_000, "UNMATCHED", null);
        saveDeposit(REFUND, LocalDate.of(2026, 12, 5), null, null, -50_000, "UNMATCHED", REFUNDED);
        jdbc.update("update app.bank_deposit set upload_id = 7 where id = ?", MATCHED);
        saveAllocation(GANGNAM_NOV, 700_000, false);
        saveAllocation(GANGNAM_DEC, 200_000, true);
    }

    private void saveDeposit(long id, LocalDate date, String account, Long contractId, int amount, String status,
                             Long refundOfId) {
        jdbc.update("insert into app.bank_deposit(id, bank_txn_no, deposit_date, depositor_name, virtual_account_no, "
                        + "contract_id, amount, match_status, source, refund_of_id, created_at) "
                        + "values (?, ?, ?, '입금자', ?, ?, ?, ?, 'UPLOAD', ?, now())",
                id, "TXN-" + id, date, account, contractId, amount, status, refundOfId);
    }

    // method는 테스트 DB의 예약어라 따옴표로 감싼다
    private void saveAllocation(long invoiceId, int amount, boolean cancelled) {
        jdbc.update("insert into app.payment_allocation(deposit_id, invoice_id, amount, \"method\", matched_at, "
                        + "cancelled_by, cancelled_at, created_at) "
                        + "values (?, ?, ?, 'AUTO', now(), ?, case when ? then now() end, now())",
                MATCHED, invoiceId, amount, cancelled ? 9L : null, cancelled);
    }

    private BankDepositSearchCondition status(DepositMatchStatus matchStatus) {
        return new BankDepositSearchCondition(matchStatus, null, null, null, null);
    }

    private BankDepositSearchCondition account(String virtualAccountNo) {
        return new BankDepositSearchCondition(null, virtualAccountNo, null, null, null);
    }

    private BankDepositSearchCondition period(LocalDate from, LocalDate to) {
        return new BankDepositSearchCondition(null, null, from, to, null);
    }

    private PaymentCandidateCondition candidate(String account, Long buildingId, String unitNo, String companyName) {
        return new PaymentCandidateCondition(account, buildingId, unitNo, companyName);
    }

    private BankDepositResponse deposit(long id) {
        return paymentService.getDeposits(status(null), 0).content().stream()
                .filter(deposit -> deposit.depositId() == id)
                .findFirst().orElseThrow();
    }

    private List<Long> depositIds(BankDepositSearchCondition condition) {
        return paymentService.getDeposits(condition, 0).content().stream()
                .map(BankDepositResponse::depositId).toList();
    }

    private List<Long> candidateIds(long depositId, PaymentCandidateCondition condition) {
        return paymentService.getCandidates(depositId, condition).stream()
                .map(UnpaidInvoiceResponse::invoiceId).toList();
    }

    private void assertError(ErrorCode expected, ThrowingCallable work) {
        assertThatThrownBy(work).isInstanceOfSatisfying(BusinessException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo(expected));
    }
}
