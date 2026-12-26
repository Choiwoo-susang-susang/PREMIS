package com.premis.domain.noi.repository;

/*
 1226_김암_테스트 전용 DB에서 월별 KPI 집계 쿼리의 결과 검증
 */

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class MonthlyKpiAggregationRepositoryTest {

    // 공실을 판단하는 기준일 (월말일)
    private static final LocalDate BASE_DATE = LocalDate.of(2026, 12, 31);

    @Autowired
    private MonthlyKpiAggregationRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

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
}
