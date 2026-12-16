package com.premis.domain.noi.service;

/*
 1216_김암_NOI 계산과 공실률·점유율의 경계값, 반올림 및 면적 검증을 확인하는 단위 테스트 구현
 */

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class NoiServiceTest {

    // 운영비가 임대료와 관리비의 합보다 크면 월간 NOI는 음수다.
    @Test
    void returnsNegativeNoiWhenExpensesExceedIncome() {
        NoiService noiService = new NoiService();

        BigDecimal rentalIncome, managementFee, operatingExpense;
        rentalIncome = BigDecimal.valueOf(100000);
        managementFee = BigDecimal.valueOf(200000);
        operatingExpense = BigDecimal.valueOf(3000000);

        BigDecimal result = noiService.calculateNoi(rentalIncome, managementFee, operatingExpense);

        assertThat(result).isEqualByComparingTo("-2700000");

    }

    // 운영비가 0원이면 NOI는 임대료와 관리비의 합과 같다.
    @Test
    void returnsTotalIncomeWhenExpensesAreZero() {
        NoiService noiService = new NoiService();
        BigDecimal rentalIncome, managementFee, operatingExpense;
        rentalIncome = BigDecimal.valueOf(100000);
        managementFee = BigDecimal.valueOf(200000);
        operatingExpense = BigDecimal.valueOf(0);

        BigDecimal result = noiService.calculateNoi(rentalIncome, managementFee, operatingExpense);
        assertThat(result).isEqualByComparingTo("300000");
    }

    // 총수익과 운영비가 같으면 NOI는 0원이다.
    @Test
    void returnsZeroNoiWhenIncomeEqualsExpenses(){
        NoiService noiService = new NoiService();
        BigDecimal rentalIncome, managementFee, operatingExpense;
        rentalIncome = BigDecimal.valueOf(100000);
        managementFee = BigDecimal.valueOf(200000);
        operatingExpense = BigDecimal.valueOf(300000);

        BigDecimal result = noiService.calculateNoi(rentalIncome, managementFee, operatingExpense);
        assertThat(result).isEqualByComparingTo("0");
    }

    // 총면적 100 중 80을 점유하면 공실률은 20%다.
    @Test
    void calculatesVacancyRate() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(100);
        occupiedArea = BigDecimal.valueOf(80);
        BigDecimal result = noiService.calculateVacancyRate(totalArea, occupiedArea);
        assertThat(result).isEqualByComparingTo("20.00");
    }

    // 총면적 100 중 80을 점유하면 점유율은 80%다.
    @Test
    void calculatesOccupancyRate() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(100);
        occupiedArea = BigDecimal.valueOf(80);
        BigDecimal result = noiService.calculateOccupancyRate(totalArea, occupiedArea);
        assertThat(result).isEqualByComparingTo("80.00");
    }

    // 총면적이 0이면 공실률 계산 시 예외가 발생한다.
    @Test
    void rejectsZeroTotalArea() {
        NoiService noiService = new NoiService();

        assertThatThrownBy(()-> noiService.calculateVacancyRate(BigDecimal.ZERO,BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("총면적은 0보다 크고 점유면적은 0 이상이어야 합니다.");
    }

    // 전체 면적을 점유하면 공실률은 0%다.
    @Test
    void returnsZeroVacancyWhenFullyOccupied() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(100);
        occupiedArea = BigDecimal.valueOf(100);
        BigDecimal result = noiService.calculateVacancyRate(totalArea, occupiedArea);
        assertThat(result).isEqualByComparingTo("0.00");
    }

    // 점유면적이 0이면 공실률은 100%다.
    @Test
    void returnsFullVacancyWhenUnoccupied() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(100);
        occupiedArea = BigDecimal.valueOf(0);
        BigDecimal result = noiService.calculateVacancyRate(totalArea, occupiedArea);
        assertThat(result).isEqualByComparingTo("100.00");
    }

    // 공실 면적이 전체의 3분의 2이면 공실률을 66.67%로 반올림한다.
    @Test
    void roundsVacancyRateUp() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(300);
        occupiedArea = BigDecimal.valueOf(100);
        BigDecimal result = noiService.calculateVacancyRate(totalArea, occupiedArea);
        assertThat(result).isEqualByComparingTo("66.67");
    }

    // 공실 면적이 전체의 3분의 1이면 공실률을 33.33%로 반올림한다.
    @Test
    void roundsVacancyRateDown() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(300);
        occupiedArea = BigDecimal.valueOf(200);
        BigDecimal result = noiService.calculateVacancyRate(totalArea, occupiedArea);
        assertThat(result).isEqualByComparingTo("33.33");
    }

    // 반올림한 공실률과 점유율의 합이 100%인지 확인한다.
    @Test
    void vacancyAndOccupancyRatesSumToOneHundred() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(300);
        occupiedArea = BigDecimal.valueOf(200);
        BigDecimal vacancyRate = noiService.calculateVacancyRate(totalArea,occupiedArea);
        BigDecimal occupiedRate = noiService.calculateOccupancyRate(totalArea, occupiedArea);
        assertThat(vacancyRate.add(occupiedRate)).isEqualByComparingTo("100");
    }

    // 당월 NOI에서 전월 NOI를 빼서 증가, 감소, 변동 없음, 전월 0원인 경우를 검증한다.
    @ParameterizedTest
    @CsvSource({
            "10000000, 8000000, 2000000",
            "8000000, 10000000, -2000000",
            "8000000, 8000000, 0",
            "8000000, 0, 8000000"
    })
    void calculatesMonthlyNoiChange(
            BigDecimal currentNoi,
            BigDecimal previousNoi,
            BigDecimal expected
    ) {
        NoiService noiService = new NoiService();
        BigDecimal result = noiService.calculateNoiChange(currentNoi, previousNoi);
        assertThat(result).isEqualByComparingTo(expected);
    }

    // 정수와 소수 면적을 포함한 여러 조합에서 공실률이 예상값과 일치하는지 확인한다.
    @ParameterizedTest
    @CsvSource({
            "100, 80, 20.00",
            "100, 100, 0.00",
            "100, 0, 100.00",
            "300, 100, 66.67",
            "300, 200, 33.33",
            "1000, 750, 25.00",
            "250, 125, 50.00",
            "1500.5, 1200.4, 20.00"
    })
    void calculatesVacancyRateForVariousAreas(
            BigDecimal totalArea,
            BigDecimal occupiedArea,
            BigDecimal expected
    ) {
        NoiService noiService = new NoiService();
        BigDecimal vacancyRate = noiService.calculateVacancyRate(totalArea, occupiedArea);
        assertThat(vacancyRate).isEqualByComparingTo(expected);
    }

    // 총면적이 0 이하이거나 점유면적이 음수 또는 총면적 초과일 때 예외와 메시지를 확인한다.
    @ParameterizedTest
    @CsvSource({
            "0, 0, 총면적은 0보다 크고 점유면적은 0 이상이어야 합니다.",
            "-100, 50, 총면적은 0보다 크고 점유면적은 0 이상이어야 합니다.",
            "100, -10, 총면적은 0보다 크고 점유면적은 0 이상이어야 합니다.",
            "100, 150, 점유면적은 총면적을 초과할 수 없습니다."
    })
    void rejectsInvalidAreasWithExpectedMessage(
            BigDecimal totalArea,
            BigDecimal occupiedArea,
            String expectedMessage
    ) {
        NoiService noiService = new NoiService();
        assertThatThrownBy(() -> noiService.calculateVacancyRate(totalArea, occupiedArea))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(expectedMessage);
    }
}
