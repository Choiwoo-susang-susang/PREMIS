package com.premis.domain.noi.entity;

/*
 1216_김암_건물별 월간 KPI를 빌더로 생성하고 계산된 NOI와 입력값이 유지되는지 확인하는 단위 테스트 작성
 */

import com.premis.domain.noi.service.NoiService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class BuildingMonthKpiTest {

    // 빌더로 만든 월간 KPI가 입력값과 계산한 NOI를 유지하고 ID와 증감액은 null인지 확인한다.
    @Test
    void preservesMonthlyKpiInputsAndCalculatedNoi() {
        LocalDate month = LocalDate.of(2026, 12, 1);
        BigDecimal rent = BigDecimal.valueOf(10_000_000);
        BigDecimal fee = BigDecimal.valueOf(2_000_000);
        BigDecimal expense = BigDecimal.valueOf(3_000_000);
        BigDecimal noi = BigDecimal.valueOf(9_000_000); // NOI = 임대료 + 관리비 - 운영비

        BuildingMonthKpi kpi = BuildingMonthKpi.builder()
                .buildingId(1L)
                .month(month)
                .rentIncome(rent)
                .mgmtIncome(fee)
                .otherIncome(BigDecimal.ZERO)
                .operatingExpense(expense)
                .noi(noi)
                .totalUnits(10)
                .noiChange(BigDecimal.valueOf(1_500_000)) // 추가
                .vacantUnits(2)
                .expenseRegistered(true)
                .comparable(false)
                .batchRunId(7L)
                .build();

        assertThat(kpi.getId()).isNull();
        assertThat(kpi.getBuildingId()).isEqualTo(1L);
        assertThat(kpi.getMonth()).isEqualTo(month);
        assertThat(kpi.getRentIncome()).isEqualByComparingTo(rent);
        assertThat(kpi.getMgmtIncome()).isEqualByComparingTo(fee);
        assertThat(kpi.getOtherIncome()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(kpi.getOperatingExpense()).isEqualByComparingTo(expense);
        assertThat(kpi.getNoi()).isEqualByComparingTo("9000000");
        assertThat(kpi.getTotalUnits()).isEqualTo(10);
        assertThat(kpi.getVacantUnits()).isEqualTo(2);
        assertThat(kpi.getExpenseRegistered()).isTrue();
        assertThat(kpi.getComparable()).isFalse();
        assertThat(kpi.getNoiChange()).isEqualByComparingTo(BigDecimal.valueOf(1_500_000));
        assertThat(kpi.getBatchRunId()).isEqualTo(7L);
    }
}
