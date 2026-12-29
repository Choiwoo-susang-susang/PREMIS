package com.premis.domain.billing.service;

import com.premis.domain.contract.entity.ContractTerm;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/*
 * 1228_김주형_일할 계산과 부가세 계산 테스트 생성
 */
class BillingCalculatorTest {

    private static final YearMonth JANUARY = YearMonth.of(2027, 1);
    private static final YearMonth APRIL = YearMonth.of(2027, 4);

    @Test
    @DisplayName("한 달을 모두 채우면 그 달의 실제 일수를 센다")
    void countsWholeMonth() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2028, 12, 31);

        assertThat(BillingCalculator.countDays(start, end, APRIL)).isEqualTo(30);
        assertThat(BillingCalculator.countDays(start, end, YearMonth.of(2027, 2))).isEqualTo(28);
        assertThat(BillingCalculator.countDays(start, end, YearMonth.of(2028, 2))).isEqualTo(29);
    }

    @Test
    @DisplayName("월 중간에 시작하거나 끝나면 시작일과 종료일도 센다")
    void countsBothEnds() {
        LocalDate middle = LocalDate.of(2027, 4, 16);

        assertThat(BillingCalculator.countDays(middle, LocalDate.of(2028, 4, 15), APRIL)).isEqualTo(15);
        assertThat(BillingCalculator.countDays(LocalDate.of(2026, 4, 17), middle, APRIL)).isEqualTo(16);
        assertThat(BillingCalculator.countDays(middle, middle, APRIL)).isEqualTo(1);
    }

    @Test
    @DisplayName("그 달과 겹치지 않으면 0일이다")
    void countsZeroOutsideMonth() {
        assertThat(BillingCalculator.countDays(
                LocalDate.of(2027, 5, 1), LocalDate.of(2028, 4, 30), APRIL)).isZero();
        assertThat(BillingCalculator.countDays(
                LocalDate.of(2026, 4, 1), LocalDate.of(2027, 3, 31), APRIL)).isZero();
    }

    @Test
    @DisplayName("임대료를 받는 날에서 렌트프리 기간은 뺀다")
    void excludesRentFreeDays() {
        ContractTerm noRentFree = term(null, null);
        ContractTerm partial = term(LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 10));
        ContractTerm whole = term(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 4, 30));

        assertThat(BillingCalculator.countRentDays(noRentFree, APRIL)).isEqualTo(30);
        assertThat(BillingCalculator.countRentDays(partial, APRIL)).isEqualTo(20);
        assertThat(BillingCalculator.countRentDays(whole, APRIL)).isZero();
    }

    @Test
    @DisplayName("날 수만큼 나누고 원 미만은 버린다")
    void proratesAndCutsBelowOneWon() {
        assertThat(BillingCalculator.prorate(won(3_000_000), 15, APRIL)).isEqualByComparingTo(won(1_500_000));
        assertThat(BillingCalculator.prorate(won(200_000), 15, APRIL)).isEqualByComparingTo(won(100_000));
        assertThat(BillingCalculator.prorate(won(1_000_000), 12, JANUARY)).isEqualByComparingTo(won(387_096));
        assertThat(BillingCalculator.prorate(won(1_000_000), 31, JANUARY)).isEqualByComparingTo(won(1_000_000));
    }

    @Test
    @DisplayName("부가세는 10%이고 원 미만은 버린다")
    void calculatesVat() {
        assertThat(BillingCalculator.calculateVat(won(1_200_000))).isEqualByComparingTo(won(120_000));
        assertThat(BillingCalculator.calculateVat(won(387_096))).isEqualByComparingTo(won(38_709));
    }

    private ContractTerm term(LocalDate rentFreeStart, LocalDate rentFreeEnd) {
        ContractTerm term = mock(ContractTerm.class);
        given(term.getStartDate()).willReturn(LocalDate.of(2027, 3, 1));
        given(term.getEndDate()).willReturn(LocalDate.of(2028, 2, 29));
        given(term.getRentFreeStart()).willReturn(rentFreeStart);
        given(term.getRentFreeEnd()).willReturn(rentFreeEnd);
        return term;
    }

    private BigDecimal won(long amount) {
        return BigDecimal.valueOf(amount);
    }
}
