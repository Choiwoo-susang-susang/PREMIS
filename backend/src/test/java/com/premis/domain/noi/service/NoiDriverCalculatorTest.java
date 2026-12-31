package com.premis.domain.noi.service;

/*
 * 1231_김암_NOI 변동 원인 분류와 금액 계산 테스트 구현
 */

import com.premis.domain.noi.dto.ContractMonthIncome;
import com.premis.domain.noi.entity.NoiDriverItem;
import com.premis.domain.noi.entity.NoiDriverType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class NoiDriverCalculatorTest {

    private static final Long KPI_ID = 100L;

    private final NoiDriverCalculator calculator = new NoiDriverCalculator();

    @Test
    @DisplayName("지난달이나 이번 달에 계약이 없으면 공실이다")
    void classifiesNewAndEndedContractAsVacancy() {
        var income = fullMonth(1L, 1_000_000, 200_000);

        assertThat(calculator.classify(null, income)).isEqualTo(NoiDriverType.VACANCY);
        assertThat(calculator.classify(income, null)).isEqualTo(NoiDriverType.VACANCY);
    }

    @Test
    @DisplayName("월 중간에 시작하거나 끝나 한 달을 채우지 못한 달이 있으면 공실이다")
    void classifiesPartialMonthAsVacancy() {
        var half = income(1L, 1_500_000, 100_000, false, 0);
        var full = fullMonth(1L, 3_000_000, 200_000);

        assertThat(calculator.classify(half, full)).isEqualTo(NoiDriverType.VACANCY);
        assertThat(calculator.classify(full, half)).isEqualTo(NoiDriverType.VACANCY);
    }

    @Test
    @DisplayName("렌트프리가 시작되거나 끝나 임대료가 바뀌면 렌트프리다")
    void classifiesRentFreeStartAndEnd() {
        var rentFree = income(1L, 0, 200_000, true, 30);
        var normal = fullMonth(1L, 1_000_000, 200_000);

        assertThat(calculator.classify(rentFree, normal)).isEqualTo(NoiDriverType.RENT_FREE);
        assertThat(calculator.classify(normal, rentFree)).isEqualTo(NoiDriverType.RENT_FREE);
    }

    @Test
    @DisplayName("렌트프리 일수가 그대로이고 임대료나 관리비가 바뀌면 임대료 변경이다")
    void classifiesRentChange() {
        var previous = fullMonth(1L, 1_000_000, 200_000);

        assertThat(calculator.classify(previous, fullMonth(1L, 1_100_000, 200_000)))
                .isEqualTo(NoiDriverType.RENT_CHANGE);
        assertThat(calculator.classify(previous, fullMonth(1L, 1_000_000, 250_000)))
                .isEqualTo(NoiDriverType.RENT_CHANGE);
    }

    @Test
    @DisplayName("소수점 자릿수만 다른 임대료는 같은 금액으로 본다")
    void ignoresScaleWhenComparingRent() {
        var previous = new ContractMonthIncome(
                1L, new BigDecimal("1000000"), new BigDecimal("200000"), true, 3);
        var current = new ContractMonthIncome(
                1L, new BigDecimal("1000000.00"), new BigDecimal("250000"), true, 0);

        assertThat(calculator.classify(previous, current)).isEqualTo(NoiDriverType.RENT_CHANGE);
    }

    @Test
    @DisplayName("끝난 계약, 계속된 계약, 새 계약을 번호로 짝지어 원인과 금액을 만든다")
    void createsContractItems() {
        var previous = List.of(
                fullMonth(2L, 1_000_000, 200_000),
                fullMonth(1L, 800_000, 100_000)
        );
        var current = List.of(
                fullMonth(3L, 500_000, 50_000),
                fullMonth(2L, 1_100_000, 200_000)
        );

        assertThat(calculator.contractItems(KPI_ID, previous, current))
                .extracting(NoiDriverItem::getKpiId, NoiDriverItem::getContractId,
                        NoiDriverItem::getDriverType, item -> item.getAmount().longValue())
                .containsExactly(
                        tuple(KPI_ID, 1L, NoiDriverType.VACANCY, -900_000L),
                        tuple(KPI_ID, 2L, NoiDriverType.RENT_CHANGE, 100_000L),
                        tuple(KPI_ID, 3L, NoiDriverType.VACANCY, 550_000L)
                );
    }

    @Test
    @DisplayName("수입이 그대로인 계약은 원인을 만들지 않는다")
    void skipsUnchangedContract() {
        var incomes = List.of(fullMonth(1L, 1_000_000, 200_000));

        assertThat(calculator.contractItems(KPI_ID, incomes, incomes)).isEmpty();
    }

    @Test
    @DisplayName("운영비가 늘면 마이너스, 줄거나 없어지면 플러스 금액이 된다")
    void createsExpenseItems() {
        var previous = Map.of(1L, won(1_000_000), 2L, won(300_000), 3L, won(50_000));
        var current = Map.of(1L, won(1_250_000), 2L, won(200_000), 4L, won(70_000));

        assertThat(calculator.expenseItems(KPI_ID, previous, current))
                .extracting(NoiDriverItem::getKpiId, NoiDriverItem::getCategoryId,
                        NoiDriverItem::getDriverType, item -> item.getAmount().longValue())
                .containsExactly(
                        tuple(KPI_ID, 1L, NoiDriverType.EXPENSE, -250_000L),
                        tuple(KPI_ID, 2L, NoiDriverType.EXPENSE, 100_000L),
                        tuple(KPI_ID, 3L, NoiDriverType.EXPENSE, 50_000L),
                        tuple(KPI_ID, 4L, NoiDriverType.EXPENSE, -70_000L)
                );
    }

    @Test
    @DisplayName("금액이 그대로인 운영비 항목은 원인을 만들지 않는다")
    void skipsUnchangedExpense() {
        var expenses = Map.of(1L, won(1_000_000));

        assertThat(calculator.expenseItems(KPI_ID, expenses, expenses)).isEmpty();
    }

    // 한 달 내내 있었고 렌트프리가 없는 계약의 월 수입을 만든다.
    private ContractMonthIncome fullMonth(Long contractId, long rent, long mgmtFee) {
        return income(contractId, rent, mgmtFee, true, 0);
    }

    private ContractMonthIncome income(
            Long contractId, long rent, long mgmtFee, boolean fullMonth, int rentFreeDays
    ) {
        return new ContractMonthIncome(contractId, won(rent), won(mgmtFee), fullMonth, rentFreeDays);
    }

    private BigDecimal won(long amount) {
        return BigDecimal.valueOf(amount);
    }
}
