package com.premis.domain.noi.dto;

/*
 1217_김암_건물별 월간 KPI와 공실률이 NOI 응답 DTO에 매핑되고 비교 불가와 증감 없음이 구분되는지 검증
 */

import com.premis.domain.noi.entity.BuildingMonthKpi;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class NoiResponseTest {

    // 건물별 월간 KPI와 별도로 전달한 공실률을 응답의 기존 13개 필드에 매핑한다.
    @Test
    void convertsBuildingMonthKpiToNoiResponse() {
        // given
        var vacancyRate = BigDecimal.valueOf(20);
        var kpi = BuildingMonthKpi.builder()
                .buildingId(1L)
                .month(LocalDate.of(2026, 12, 1))
                .rentIncome(BigDecimal.valueOf(10_000_000))
                .mgmtIncome(BigDecimal.valueOf(2_000_000))
                .otherIncome(BigDecimal.valueOf(500_000))
                .operatingExpense(BigDecimal.valueOf(3_000_000))
                .noi(BigDecimal.valueOf(9_500_000))
                .masterLeaseRegistered(true)
                .landlordPayment(BigDecimal.valueOf(7_000_000))
                .noiChange(BigDecimal.valueOf(1_500_000))
                .comparable(true)
                .expenseRegistered(true)
                .build();

        // when
        var result = NoiResponse.from(kpi, vacancyRate);

        // then
        assertThat(result.buildingId()).isEqualTo(kpi.getBuildingId());
        assertThat(result.month()).isEqualTo(kpi.getMonth());
        assertThat(result.rentIncome()).isEqualByComparingTo(kpi.getRentIncome());
        assertThat(result.mgmtIncome()).isEqualByComparingTo(kpi.getMgmtIncome());
        assertThat(result.otherIncome()).isEqualByComparingTo(kpi.getOtherIncome());
        assertThat(result.operatingExpense()).isEqualByComparingTo(kpi.getOperatingExpense());
        assertThat(result.noi()).isEqualByComparingTo(kpi.getNoi());
        assertThat(result.landlordPayment()).isEqualByComparingTo("7000000");
        assertThat(result.subleaseProfit()).isEqualByComparingTo("2500000");
        assertThat(result.vacancyRate()).isEqualByComparingTo(vacancyRate);
        assertThat(result.noiChange()).isEqualByComparingTo(kpi.getNoiChange());
        assertThat(result.comparable()).isTrue();
        assertThat(result.expenseRegistered()).isTrue();
    }

    // 당월 운영비가 등록되어도 전월과 비교할 수 없으면 증감액은 null로 유지한다.
    @Test
    void preservesNullNoiChangeWhenNotComparable() {
        var kpi = BuildingMonthKpi.builder()
                .expenseRegistered(true)
                .comparable(false)
                .noiChange(null)
                .build();

        var result = NoiResponse.from(kpi, BigDecimal.ZERO);

        assertThat(result.expenseRegistered()).isTrue();
        assertThat(result.comparable()).isFalse();
        assertThat(result.noiChange()).isNull();
    }

    // 전월과 당월 NOI가 같으면 증감액 0원을 그대로 유지한다.
    @Test
    void preservesZeroNoiChangeWhenComparable() {
        var kpi = BuildingMonthKpi.builder()
                .expenseRegistered(true)
                .comparable(true)
                .noiChange(BigDecimal.ZERO)
                .build();

        var result = NoiResponse.from(kpi, BigDecimal.TEN);

        assertThat(result.comparable()).isTrue();
        assertThat(result.noiChange()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    // 금액과 점유율의 타입이 같아도 각 지표가 올바른 필드에 전달되어야 한다.
    @Test
    void mapsOccupancyAndMasterLeaseMetrics() {
        var kpi = BuildingMonthKpi.builder()
                .fullOccupancyIncome(BigDecimal.valueOf(13_000_000))
                .vacancyLoss(BigDecimal.valueOf(2_000_000))
                .breakevenOccupancy(new BigDecimal("65.25"))
                .targetMissingUnits(1)
                .masterLeaseRegistered(true)
                .build();

        var response = NoiResponse.from(kpi, BigDecimal.valueOf(20));

        assertThat(response.fullOccupancyIncome()).isEqualByComparingTo("13000000");
        assertThat(response.vacancyLoss()).isEqualByComparingTo("2000000");
        assertThat(response.breakevenOccupancy()).isEqualByComparingTo("65.25");
        assertThat(response.targetMissingUnits()).isEqualTo(1);
        assertThat(response.masterLeaseRegistered()).isTrue();
    }
}
