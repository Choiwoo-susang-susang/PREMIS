package com.premis.domain.noi.repository;

/*
 1217_김암_테스트 전용 DB에서 건물별 월간 KPI의 단건·월별·기간별 조회와 존재 여부 검증
 */

import com.premis.domain.noi.entity.BuildingMonthKpi;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

import com.premis.domain.noi.service.NoiService;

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
class BuildingMonthKpiRepositoryTest {

    private static final LocalDate DECEMBER = LocalDate.of(2026, 12, 1);
    private static final LocalDate JANUARY = DECEMBER.plusMonths(1);
    private static final LocalDate FEBRUARY = DECEMBER.plusMonths(2);

    @Autowired
    private BuildingMonthKpiRepository repository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        // 날짜순과 ID 순서를 다르게 두고, 다른 건물과 기간 밖의 행도 포함한다.
        repository.saveAllAndFlush(List.of(
                kpi(1L, 1L, FEBRUARY),
                kpi(2L, 2L, JANUARY),
                kpi(3L, 1L, DECEMBER),
                kpi(4L, 1L, JANUARY),
                kpi(5L, 1L, DECEMBER.minusMonths(1)),
                kpi(6L, 1L, FEBRUARY.plusMonths(1))
        ));
        entityManager.clear();
    }

    // 같은 달에 두 건물의 데이터가 있어도 요청한 건물의 KPI만 조회한다.
    @Test
    void findsKpiByBuildingAndMonth() {
        assertThat(repository.findByBuildingIdAndMonth(1L, JANUARY))
                .map(BuildingMonthKpi::getId)
                .contains(4L);
    }

    // 다른 건물에만 해당 월 데이터가 있으면 빈 Optional을 반환한다.
    @Test
    void returnsEmptyWhenBuildingHasNoKpiForMonth() {
        assertThat(repository.findByBuildingIdAndMonth(2L, DECEMBER)).isEmpty();
    }

    // 지정한 월의 모든 건물을 조회하며 반환 순서는 가정하지 않는다.
    @Test
    void findsAllBuildingsForMonth() {
        assertThat(repository.findAllByMonth(JANUARY))
                .extracting(BuildingMonthKpi::getId)
                .containsExactlyInAnyOrder(2L, 4L);
    }

    // 연도가 바뀌어도 시작 월과 종료 월을 포함해 해당 건물의 자료만 월순으로 조회한다.
    @Test
    void findsBuildingKpisInAscendingOrderIncludingBothMonths() {
        List<BuildingMonthKpi> result = repository
                .findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(1L, DECEMBER, FEBRUARY);

        assertThat(result).extracting(BuildingMonthKpi::getMonth)
                .containsExactly(DECEMBER, JANUARY, FEBRUARY);
        assertThat(result).extracting(BuildingMonthKpi::getBuildingId).containsOnly(1L);
    }

    // 건물과 월이 모두 일치하는 행이 있을 때만 true를 반환한다.
    @Test
    void checksExistenceByBuildingAndMonth() {
        assertThat(repository.existsByBuildingIdAndMonth(2L, JANUARY)).isTrue();
        assertThat(repository.existsByBuildingIdAndMonth(2L, DECEMBER)).isFalse();
        assertThat(repository.existsByBuildingIdAndMonth(3L, JANUARY)).isFalse();
    }

    @Test
    void readsMonthlyPaymentsAcrossBuildings() {
        var month = YearMonth.of(2027, 4);
        repository.saveAllAndFlush(List.of(
                BuildingMonthKpi.builder().id(7L).buildingId(1L).month(month.atDay(1))
                        .totalUnits(10).vacantUnits(2).expenseRegistered(true)
                        .noi(BigDecimal.valueOf(900)).landlordPayment(BigDecimal.valueOf(700)).build(),
                BuildingMonthKpi.builder().id(8L).buildingId(2L).month(month.atDay(1))
                        .totalUnits(5).vacantUnits(1).expenseRegistered(true)
                        .noi(BigDecimal.valueOf(500)).build()
        ));
        entityManager.clear();

        var results = new NoiService(repository).getKpis(null, month, month);
        assertThat(results).hasSize(2);
        assertThat(results).filteredOn(r -> r.buildingId().equals(1L)).singleElement().satisfies(r -> {
            assertThat(r.noi()).isEqualByComparingTo("900");
            assertThat(r.landlordPayment()).isEqualByComparingTo("700");
            assertThat(r.subleaseProfit()).isEqualByComparingTo("200");
        });
        assertThat(results).filteredOn(r -> r.buildingId().equals(2L)).singleElement().satisfies(r -> {
            assertThat(r.landlordPayment()).isNull();
            assertThat(r.subleaseProfit()).isNull();
        });
    }

    private BuildingMonthKpi kpi(Long id, Long buildingId, LocalDate month) {
        return BuildingMonthKpi.builder()
                .id(id)
                .buildingId(buildingId)
                .month(month)
                .build();
    }
}
