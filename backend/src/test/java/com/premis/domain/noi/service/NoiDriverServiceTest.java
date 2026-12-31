package com.premis.domain.noi.service;

/*
 * 1231_김암_월마감 때 NOI 변동 원인을 조회·계산해 저장하는 흐름을 테스트 전용 DB에서 검증
 */

import com.premis.domain.noi.entity.BuildingMonthKpi;
import com.premis.domain.noi.entity.NoiDriverItem;
import com.premis.domain.noi.entity.NoiDriverType;
import com.premis.domain.noi.repository.BuildingMonthKpiRepository;
import com.premis.domain.noi.repository.NoiDriverItemRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.transaction.BeforeTransaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({NoiDriverService.class, NoiDriverCalculator.class})
class NoiDriverServiceTest {

    private static final YearMonth FEBRUARY = YearMonth.of(2026, 2);
    private static final YearMonth MARCH = YearMonth.of(2026, 3);
    private static final Long BUILDING_ID = 1L;
    private static final Long ELECTRICITY = 1L;
    private static final Long CLEANING = 2L;

    @Autowired
    private NoiDriverService noiDriverService;

    @Autowired
    private NoiDriverItemRepository noiDriverItemRepository;

    @Autowired
    private BuildingMonthKpiRepository buildingMonthKpiRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    // 운영비 테이블은 아직 엔티티가 없어 자동으로 만들어지지 않으므로 조회에 필요한 컬럼만 직접 만든다.
    // 테이블을 만들면 트랜잭션이 커밋되므로 테스트 데이터를 넣기 전에 실행한다.
    @BeforeTransaction
    void createExpenseTables() {
        jdbc.execute("create table if not exists app.expense_category("
                + "id bigint primary key, name varchar(50) not null, is_capex boolean not null, is_lease_payment boolean not null)");
        jdbc.execute("create table if not exists app.expense_entry("
                + "building_id bigint not null, category_id bigint not null, expense_month date not null, "
                + "amount numeric(15, 0) not null, status varchar(10) not null)");
    }

    @BeforeEach
    void setUp() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (?, 1, 'B빌딩', true, now())", BUILDING_ID);
        jdbc.update("insert into app.expense_category(id, name, is_capex, is_lease_payment) "
                + "values (?, '전기료', false, false), (?, '청소비', false, false)", ELECTRICITY, CLEANING);
    }

    @Test
    @DisplayName("새 계약, 렌트프리 종료, 갱신 인상과 운영비 증감을 나눠 저장하고 합계는 NOI 증감과 같다")
    void savesDriversByCause() {
        // 1번: 3월에 새로 시작
        insertContract(1L);
        insertTerm(1L, "2026-03-01", "2027-02-28", null, null);
        insertIncome(1L, MARCH, 700_000, 100_000);
        // 2번: 2월 말에 렌트프리가 끝남
        insertContract(2L);
        insertTerm(2L, "2026-01-01", "2026-12-31", "2026-01-01", "2026-02-28");
        insertIncome(2L, FEBRUARY, 0, 200_000);
        insertIncome(2L, MARCH, 1_000_000, 200_000);
        // 3번: 2월 말에 끝나고 3월 1일부터 오른 임대료로 갱신
        insertContract(3L);
        insertTerm(3L, "2025-03-01", "2026-02-28", null, null);
        insertTerm(3L, "2026-03-01", "2027-02-28", null, null);
        insertIncome(3L, FEBRUARY, 1_000_000, 100_000);
        insertIncome(3L, MARCH, 1_200_000, 100_000);
        insertExpense(ELECTRICITY, FEBRUARY, 400_000);
        insertExpense(ELECTRICITY, MARCH, 500_000);
        insertExpense(CLEANING, FEBRUARY, 200_000);
        insertExpense(CLEANING, MARCH, 150_000);
        saveKpi(FEBRUARY, 700_000, true, null);
        var march = saveKpi(MARCH, 2_650_000, true, 1_950_000L);

        noiDriverService.saveAllDrivers(MARCH);

        var items = findItems(march);
        assertThat(items)
                .extracting(NoiDriverItem::getDriverType, NoiDriverItem::getContractId,
                        NoiDriverItem::getCategoryId, item -> item.getAmount().longValue())
                .containsExactlyInAnyOrder(
                        tuple(NoiDriverType.VACANCY, 1L, null, 800_000L),
                        tuple(NoiDriverType.RENT_FREE, 2L, null, 1_000_000L),
                        tuple(NoiDriverType.RENT_CHANGE, 3L, null, 200_000L),
                        tuple(NoiDriverType.EXPENSE, null, ELECTRICITY, -100_000L),
                        tuple(NoiDriverType.EXPENSE, null, CLEANING, 50_000L)
                );
        assertThat(items.stream().mapToLong(item -> item.getAmount().longValue()).sum()).isEqualTo(1_950_000L);
    }

    @Test
    @DisplayName("전기료만 25% 오르면 전기료가 가장 큰 원인이다")
    void findsPlantedCauseAsLargest() {
        insertContract(1L);
        insertTerm(1L, "2026-01-01", "2026-12-31", null, null);
        insertIncome(1L, FEBRUARY, 5_000_000, 100_000);
        insertIncome(1L, MARCH, 5_000_000, 150_000);
        insertExpense(ELECTRICITY, FEBRUARY, 2_000_000);
        insertExpense(ELECTRICITY, MARCH, 2_500_000);
        saveKpi(FEBRUARY, 3_100_000, true, null);
        var march = saveKpi(MARCH, 2_650_000, true, -450_000L);

        noiDriverService.saveAllDrivers(MARCH);

        var largest = findItems(march).stream()
                .max(Comparator.comparing(item -> item.getAmount().abs()))
                .orElseThrow();
        assertThat(largest.getCategoryId()).isEqualTo(ELECTRICITY);
        assertThat(largest.getAmount()).isEqualByComparingTo("-500000");
    }

    @Test
    @DisplayName("월 중간에 시작한 계약은 다음 달에 늘어난 금액도 공실로 본다")
    void treatsMonthAfterMidMonthStartAsVacancy() {
        insertContract(1L);
        insertTerm(1L, "2026-02-15", "2027-02-14", null, null);
        insertIncome(1L, FEBRUARY, 500_000, 50_000);
        insertIncome(1L, MARCH, 1_000_000, 100_000);
        saveKpi(FEBRUARY, 550_000, true, null);
        var march = saveKpi(MARCH, 1_100_000, true, 550_000L);

        noiDriverService.saveAllDrivers(MARCH);

        assertThat(findItems(march))
                .extracting(NoiDriverItem::getDriverType, item -> item.getAmount().longValue())
                .containsExactly(tuple(NoiDriverType.VACANCY, 550_000L));
    }

    @Test
    @DisplayName("원인 합계가 NOI 증감과 다르면 저장하지 않고 오류 없이 끝난다")
    void skipsWhenTotalDiffersFromNoiChange() {
        insertExpense(ELECTRICITY, FEBRUARY, 400_000);
        insertExpense(ELECTRICITY, MARCH, 500_000);
        saveKpi(FEBRUARY, -400_000, true, null);
        var march = saveKpi(MARCH, -500_000, true, -999_999L);

        noiDriverService.saveAllDrivers(MARCH);

        assertThat(findItems(march)).isEmpty();
    }

    @Test
    @DisplayName("전월과 비교할 수 없으면 원인을 저장하지 않는다")
    void skipsWhenNotComparable() {
        insertExpense(ELECTRICITY, MARCH, 500_000);
        var march = saveKpi(MARCH, -500_000, false, null);

        noiDriverService.saveAllDrivers(MARCH);

        assertThat(findItems(march)).isEmpty();
    }

    @Test
    @DisplayName("다시 실행하면 예전 원인을 지우고 새로 저장한다")
    void replacesDriversWhenRunAgain() {
        insertExpense(ELECTRICITY, FEBRUARY, 400_000);
        insertExpense(ELECTRICITY, MARCH, 500_000);
        saveKpi(FEBRUARY, -400_000, true, null);
        var march = saveKpi(MARCH, -500_000, true, -100_000L);

        noiDriverService.saveAllDrivers(MARCH);
        noiDriverService.saveAllDrivers(MARCH);

        assertThat(findItems(march))
                .extracting(item -> item.getAmount().longValue())
                .containsExactly(-100_000L);
    }

    // 저장된 원인을 DB에서 다시 읽는다.
    private List<NoiDriverItem> findItems(BuildingMonthKpi kpi) {
        entityManager.flush();
        entityManager.clear();
        return noiDriverItemRepository.findAll().stream()
                .filter(item -> item.getKpiId().equals(kpi.getId()))
                .toList();
    }

    private BuildingMonthKpi saveKpi(YearMonth month, long noi, boolean comparable, Long noiChange) {
        return buildingMonthKpiRepository.saveAndFlush(BuildingMonthKpi.builder()
                .buildingId(BUILDING_ID)
                .month(month.atDay(1))
                .noi(BigDecimal.valueOf(noi))
                .leasePayment(BigDecimal.ZERO)
                .totalUnits(10)
                .vacantUnits(0)
                .expenseRegistered(true)
                .comparable(comparable)
                .noiChange(noiChange == null ? null : BigDecimal.valueOf(noiChange))
                .build());
    }

    // 계약마다 호실 하나를 함께 만든다. 호실 번호는 계약 번호와 같다.
    private void insertContract(Long id) {
        jdbc.update("insert into app.unit(id, building_id, unit_no, floor, area, target_rent, is_active, created_at) "
                + "values (?, ?, ?, 1, 66, 1000000, true, now())", id, BUILDING_ID, "10" + id);
        jdbc.update("insert into app.contract(id, unit_id, tenant_id, approval_status, "
                + "deposit, source, renewal_status, created_at) "
                + "values (?, ?, 1, 'APPROVED', 0, 'MANUAL', 'NONE', now())", id, id);
    }

    // 계약 조건을 넣는다. 렌트프리가 없으면 두 날짜를 null로 넣는다.
    private void insertTerm(Long contractId, String start, String end, String rentFreeStart, String rentFreeEnd) {
        jdbc.update("insert into app.contract_term(contract_id, unit_id, start_date, end_date, rent, "
                        + "rent_free_start, rent_free_end, created_at) values (?, ?, ?, ?, 1000000, ?, ?, now())",
                contractId, contractId, LocalDate.parse(start), LocalDate.parse(end),
                rentFreeStart == null ? null : LocalDate.parse(rentFreeStart),
                rentFreeEnd == null ? null : LocalDate.parse(rentFreeEnd));
    }

    // 계약의 한 달 청구를 임대료와 관리비 두 줄로 넣는다.
    private void insertIncome(Long contractId, YearMonth month, long rent, long mgmtFee) {
        var invoiceId = contractId * 100 + month.getMonthValue();
        jdbc.update("insert into app.invoice(id, contract_id, contract_term_id, billing_month, due_date, "
                        + "total_amount, paid_amount, status, source, created_at) "
                        + "values (?, ?, 1, ?, ?, 0, 0, 'UNPAID', 'BATCH', now())",
                invoiceId, contractId, month.atDay(1), month.atEndOfMonth());
        insertLine(invoiceId, "RENT", month, rent);
        insertLine(invoiceId, "MGMT", month, mgmtFee);
    }

    private void insertLine(Long invoiceId, String lineType, YearMonth month, long amount) {
        jdbc.update("insert into app.invoice_line(invoice_id, line_type, service_month, is_adjustment, "
                        + "supply_amount, vat_amount, created_at) values (?, ?, ?, false, ?, 0, now())",
                invoiceId, lineType, month.atDay(1), amount);
    }

    private void insertExpense(Long categoryId, YearMonth month, long amount) {
        jdbc.update("insert into app.expense_entry(building_id, category_id, expense_month, amount, status) "
                + "values (?, ?, ?, ?, 'ACTIVE')", BUILDING_ID, categoryId, month.atDay(1), amount);
    }
}
