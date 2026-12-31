package com.premis.domain.noi.repository;

/*
 1226_김암_테스트 전용 DB에서 월별 KPI 집계 쿼리의 결과 검증
 1231_김암_계약별 수입과 항목별 운영비 조회 테스트 추가
 */

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.transaction.BeforeTransaction;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class MonthlyKpiAggregationRepositoryTest {

    // 공실을 판단하는 기준일 (월말일)
    private static final LocalDate BASE_DATE = LocalDate.of(2026, 12, 31);

    private static final LocalDate MONTH = LocalDate.of(2026, 12, 1);

    @Autowired
    private MonthlyKpiAggregationRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    // 운영비 테이블은 아직 엔티티가 없어 자동으로 만들어지지 않으므로 조회에 필요한 컬럼만 직접 만든다.
    // 테이블을 만들면 트랜잭션이 커밋되므로 테스트 데이터를 넣기 전에 실행한다.
    @BeforeTransaction
    void createExpenseTables() {
        jdbc.execute("create table if not exists app.expense_category("
                + "id bigint primary key, is_capex boolean not null, is_lease_payment boolean not null)");
        jdbc.execute("create table if not exists app.expense_entry("
                + "building_id bigint not null, category_id bigint not null, expense_month date not null, "
                + "amount numeric(15, 0) not null, status varchar(10) not null)");
    }

    // 1번 건물: 101호 임대 중, 102호 공실, 103호 사용 안 함, 104호 공실이면서 목표 임대료 미입력
    // 2번 건물: 201호 공실
    @BeforeEach
    void setUp() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        insertBuilding(1L, "강남빌딩");
        insertBuilding(2L, "역삼빌딩");
        insertUnit(1L, 1L, "101", 1_000_000, true);
        insertUnit(2L, 1L, "102", 2_000_000, true);
        insertUnit(3L, 1L, "103", 5_000_000, false);
        insertUnit(4L, 2L, "201", 7_000_000, true);
        insertUnit(5L, 1L, "104", 0, true);
        insertApprovedContract(1L, 1L, LocalDate.of(2026, 1, 1), BASE_DATE);
    }

    // 해당 건물에서 사용 중인 호실의 목표 임대료만 더한다.
    @Test
    void sumsTargetRentOfActiveUnitsInBuilding() {
        var result = repository.findFullOccupancyIncome(1L);

        assertThat(result).isEqualByComparingTo("3000000");
    }

    // 호실이 없는 건물의 만실 수입은 null이 아니라 0원이다.
    @Test
    void returnsZeroFullOccupancyIncomeWhenBuildingHasNoUnits() {
        var result = repository.findFullOccupancyIncome(3L);
        assertThat(result).isZero();
    }

    // 기준일에 비어 있는 호실의 목표 임대료만 더한다.
    @Test
    void sumsTargetRentOfVacantUnits() {
        var result = repository.findVacancyLoss(1L, BASE_DATE);
        assertThat(result).isEqualByComparingTo("2000000");

    }

    // 활성 호실 중 목표 임대료가 0원인 호실만 센다.
    @Test
    void countsActiveUnitsWithoutTargetRent() {
        var result = repository.countTargetMissingUnits(1L);
        assertThat(result).isEqualTo(1);
    }

    // 같은 계약의 청구 항목은 임대료와 관리비로 나눠 한 줄로 더하고, 취소된 청구와 다른 달·다른 건물은 뺀다.
    @Test
    void sumsIncomeByContract() {
        insertApprovedContract(2L, 2L, LocalDate.of(2026, 12, 16), BASE_DATE);
        insertApprovedContract(3L, 4L, LocalDate.of(2026, 1, 1), BASE_DATE);
        insertInvoice(1L, 1L, "UNPAID");
        insertInvoice(2L, 1L, "CANCELLED");
        insertInvoice(3L, 2L, "UNPAID");
        insertInvoice(4L, 3L, "UNPAID");
        insertLine(1L, "RENT", MONTH, 1_000_000);
        insertLine(1L, "MGMT", MONTH, 150_000);
        insertLine(1L, "MGMT", MONTH, 50_000);
        insertLine(1L, "RENT", MONTH.minusMonths(1), 90_000);
        insertLine(2L, "RENT", MONTH, 9_000_000);
        insertLine(3L, "RENT", MONTH, 500_000);
        insertLine(4L, "RENT", MONTH, 7_000_000);

        var result = repository.findContractIncomes(1L, MONTH);

        assertThat(result)
                .extracting(row -> row.getContractId(),
                        row -> row.getRent().longValue(), row -> row.getMgmtFee().longValue())
                .containsExactlyInAnyOrder(
                        tuple(1L, 1_000_000L, 200_000L),
                        tuple(2L, 500_000L, 0L)
                );

        // 계약별 금액을 합치면 건물 전체 수입과 같아야 원인 합계가 NOI 증감과 맞는다.
        var total = repository.findMonthlyIncome(1L, MONTH);
        assertThat(total.getRentIncome()).isEqualByComparingTo("1500000");
        assertThat(total.getMgmtIncome()).isEqualByComparingTo("200000");
    }

    // 운영비는 항목별로 더하고 대체된 전표, 자본적 지출, 임대인 지급액과 다른 달·다른 건물은 뺀다.
    @Test
    void sumsOperatingExpenseByCategory() {
        insertCategory(1L, false, false);
        insertCategory(2L, false, false);
        insertCategory(3L, true, false);
        insertCategory(4L, false, true);
        insertExpense(1L, 1L, MONTH, 300_000, "ACTIVE");
        insertExpense(1L, 1L, MONTH, 200_000, "ACTIVE");
        insertExpense(1L, 1L, MONTH, 900_000, "REPLACED");
        insertExpense(1L, 1L, MONTH.minusMonths(1), 800_000, "ACTIVE");
        insertExpense(1L, 2L, MONTH, 100_000, "ACTIVE");
        insertExpense(1L, 3L, MONTH, 40_000_000, "ACTIVE");
        insertExpense(1L, 4L, MONTH, 5_000_000, "ACTIVE");
        insertExpense(2L, 1L, MONTH, 700_000, "ACTIVE");

        var result = repository.findCategoryExpense(1L, MONTH);

        assertThat(result)
                .extracting(row -> row.getCategoryId(), row -> row.getAmount().longValue())
                .containsExactlyInAnyOrder(tuple(1L, 500_000L), tuple(2L, 100_000L));

        // 항목별 금액을 합치면 건물 전체 운영비와 같아야 한다.
        assertThat(repository.findMonthlyOperatingExpense(1L, MONTH)).isEqualByComparingTo("600000");
    }

    // 청구나 전표가 없는 달은 빈 목록이다.
    @Test
    void returnsEmptyListsWhenMonthHasNoData() {
        assertThat(repository.findContractIncomes(1L, MONTH)).isEmpty();
        assertThat(repository.findCategoryExpense(1L, MONTH)).isEmpty();
    }

    // 활성 건물을 넣는다.
    private void insertBuilding(Long id, String name) {
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (?, 1, ?, true, now())", id, name);
    }

    // 목표 임대료와 활성 여부를 지정해 호실을 넣는다.
    private void insertUnit(Long id, Long buildingId, String unitNo, long targetRent, boolean active) {
        jdbc.update("insert into app.unit(id, building_id, unit_no, floor, area, target_rent, is_active, created_at) "
                + "values (?, ?, ?, 1, 66, ?, ?, now())", id, buildingId, unitNo, targetRent, active);
    }

    // 호실에 승인된 계약과 계약 기간을 넣는다.
    private void insertApprovedContract(Long id, Long unitId, LocalDate startDate, LocalDate endDate) {
        jdbc.update("insert into app.contract(id, unit_id, tenant_id, approval_status, "
                + "deposit, source, renewal_status, created_at) "
                + "values (?, ?, 1, 'APPROVED', 0, 'MANUAL', 'NONE', now())", id, unitId);
        jdbc.update("insert into app.contract_term(contract_id, unit_id, start_date, end_date, rent, created_at) "
                + "values (?, ?, ?, ?, 1000000, now())", id, unitId, startDate, endDate);
    }

    // 계약의 12월 청구를 넣는다.
    private void insertInvoice(Long id, Long contractId, String status) {
        jdbc.update("insert into app.invoice(id, contract_id, contract_term_id, billing_month, due_date, "
                + "total_amount, paid_amount, status, source, created_at) "
                + "values (?, ?, 1, ?, ?, 0, 0, ?, 'BATCH', now())", id, contractId, MONTH, BASE_DATE, status);
    }

    // 청구에 임대료(RENT)나 관리비(MGMT) 항목을 넣는다.
    private void insertLine(Long invoiceId, String lineType, LocalDate serviceMonth, long supplyAmount) {
        jdbc.update("insert into app.invoice_line(invoice_id, line_type, service_month, is_adjustment, "
                + "supply_amount, vat_amount, created_at) "
                + "values (?, ?, ?, false, ?, 0, now())", invoiceId, lineType, serviceMonth, supplyAmount);
    }

    // 자본적 지출과 임대인 지급액 여부를 지정해 운영비 항목을 넣는다.
    private void insertCategory(Long id, boolean capex, boolean leasePayment) {
        jdbc.update("insert into app.expense_category(id, is_capex, is_lease_payment) values (?, ?, ?)",
                id, capex, leasePayment);
    }

    // 건물의 운영비 전표를 넣는다.
    private void insertExpense(Long buildingId, Long categoryId, LocalDate month, long amount, String status) {
        jdbc.update("insert into app.expense_entry(building_id, category_id, expense_month, amount, status) "
                + "values (?, ?, ?, ?, ?)", buildingId, categoryId, month, amount, status);
    }
}
