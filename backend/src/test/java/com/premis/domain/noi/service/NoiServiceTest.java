package com.premis.domain.noi.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class NoiServiceTest {
    @Test
    void MonthlyNOICalculate () {
        NoiService noiService = new NoiService();

        BigDecimal rentalIncome, managementFee, operatingExpense;
        rentalIncome = BigDecimal.valueOf(100000);
        managementFee = BigDecimal.valueOf(200000);
        operatingExpense = BigDecimal.valueOf(3000000);

        BigDecimal result = noiService.calculateNoi(rentalIncome, managementFee, operatingExpense);

        assertThat(result).isEqualByComparingTo("-2700000");

    }

    @Test
    void 운영비_0원() {
        NoiService noiService = new NoiService();
        BigDecimal rentalIncome, managementFee, operatingExpense;
        rentalIncome = BigDecimal.valueOf(100000);
        managementFee = BigDecimal.valueOf(200000);
        operatingExpense = BigDecimal.valueOf(0);

        BigDecimal result = noiService.calculateNoi(rentalIncome, managementFee, operatingExpense);
        assertThat(result).isEqualByComparingTo("300000");
    }

    @Test
    void 수익과_운영비가_동일한_경우(){
        NoiService noiService = new NoiService();
        BigDecimal rentalIncome, managementFee, operatingExpense;
        rentalIncome = BigDecimal.valueOf(100000);
        managementFee = BigDecimal.valueOf(200000);
        operatingExpense = BigDecimal.valueOf(300000);

        BigDecimal result = noiService.calculateNoi(rentalIncome, managementFee, operatingExpense);
        assertThat(result).isEqualByComparingTo("0");
    }
    @Test
    void 공실률_계산() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(100);
        occupiedArea = BigDecimal.valueOf(80);
        BigDecimal result = noiService.calculateVacancyRate(totalArea, occupiedArea);
        assertThat(result).isEqualByComparingTo("20.00");
    }

    @Test
    void 점유률_계산() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(100);
        occupiedArea = BigDecimal.valueOf(80);
        BigDecimal result = noiService.calculateOccupancyRate(totalArea, occupiedArea);
        assertThat(result).isEqualByComparingTo("80.00");
    }
    @Test
    void 총면적_0이면_예외() {
        NoiService noiService = new NoiService();

        assertThatThrownBy(()-> noiService.calculateVacancyRate(BigDecimal.ZERO,BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("총면적은 0보다 크고 점유면적은 0 이상이어야 합니다.");
    }
    @Test
    void 전체_입주() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(100);
        occupiedArea = BigDecimal.valueOf(100);
        BigDecimal result = noiService.calculateVacancyRate(totalArea, occupiedArea);
        assertThat(result).isEqualByComparingTo("0.00");
    }

    @Test
    void 전체공실() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(100);
        occupiedArea = BigDecimal.valueOf(0);
        BigDecimal result = noiService.calculateVacancyRate(totalArea, occupiedArea);
        assertThat(result).isEqualByComparingTo("100.00");
    }

    @Test
    void 공실률_반올림() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(300);
        occupiedArea = BigDecimal.valueOf(100);
        BigDecimal result = noiService.calculateVacancyRate(totalArea, occupiedArea);
        assertThat(result).isEqualByComparingTo("66.67");
    }
    @Test
    void 공실률_반내림() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(300);
        occupiedArea = BigDecimal.valueOf(200);
        BigDecimal result = noiService.calculateVacancyRate(totalArea, occupiedArea);
        assertThat(result).isEqualByComparingTo("33.33");
    }

    @Test
    void 공실률_임대율_합계() {
        NoiService noiService = new NoiService();
        BigDecimal totalArea, occupiedArea;
        totalArea = BigDecimal.valueOf(300);
        occupiedArea = BigDecimal.valueOf(200);
        BigDecimal vacancyRate = noiService.calculateVacancyRate(totalArea,occupiedArea);
        BigDecimal occupiedRate = noiService.calculateOccupancyRate(totalArea, occupiedArea);
        assertThat(vacancyRate.add(occupiedRate)).isEqualByComparingTo("100");
    }
}
