package com.premis.domain.billing.service;

import com.premis.domain.contract.entity.ContractTerm;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

/*
 * 1228_김주형_월 청구의 일할 계산과 부가세 계산 생성
 */
// 날짜와 금액만 계산한다. DB는 쓰지 않는다
public final class BillingCalculator {

    private BillingCalculator() {
    }

    // 기간 중 그 달에 들어가는 날 수. 시작일과 종료일도 센다, 그 달과 겹치지 않으면 0
    public static long countDays(LocalDate start, LocalDate end, YearMonth month) {
        LocalDate from = start.isAfter(month.atDay(1)) ? start : month.atDay(1);
        LocalDate to = end.isBefore(month.atEndOfMonth()) ? end : month.atEndOfMonth();
        if (from.isAfter(to)) {
            return 0;
        }
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    // 임대료를 받는 날 수. 렌트프리 기간은 뺀다
    public static long countRentDays(ContractTerm term, YearMonth month) {
        long days = countDays(term.getStartDate(), term.getEndDate(), month);
        if (term.getRentFreeStart() == null) {
            return days;
        }
        return days - countDays(term.getRentFreeStart(), term.getRentFreeEnd(), month);
    }

    // 월 금액을 날 수만큼 나눈다. 그 달의 실제 일수로 나누고 원 미만은 버린다
    public static BigDecimal prorate(BigDecimal monthlyAmount, long days, YearMonth month) {
        return monthlyAmount.multiply(BigDecimal.valueOf(days))
                .divide(BigDecimal.valueOf(month.lengthOfMonth()), 0, RoundingMode.DOWN);
    }

    // 부가세는 공급가액의 10%. 원 미만은 버린다
    public static BigDecimal calculateVat(BigDecimal supplyAmount) {
        return supplyAmount.divide(BigDecimal.TEN, 0, RoundingMode.DOWN);
    }
}
