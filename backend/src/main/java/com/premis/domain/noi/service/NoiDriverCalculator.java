package com.premis.domain.noi.service;
/*
 * 1231_김암_NOI 변동 원인 분류 구현
 */

import com.premis.domain.noi.dto.ContractMonthIncome;
import com.premis.domain.noi.entity.NoiDriverItem;
import com.premis.domain.noi.entity.NoiDriverType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class NoiDriverCalculator {

    // 지난달과 이번달을 비교해 계약 하나의 수입이 바뀐 원인을 고른다. 계약이 없던 달은 null이다.
    NoiDriverType classify(ContractMonthIncome previous, ContractMonthIncome current) {
        if ((previous == null || current == null) || (!previous.fullMonth() || !current.fullMonth())) {
            return NoiDriverType.VACANCY;
        }
        if ((previous.rentFreeDays() != current.rentFreeDays()) && (previous.rent().compareTo(current.rent()) != 0)) {
            return NoiDriverType.RENT_FREE;
        }
        return NoiDriverType.RENT_CHANGE;
    }

    // 계약 하나의 한달 수입(임대료 + 관리비)을 구한다. 계약이 없던달은 0원이다.
    private BigDecimal totalOf(ContractMonthIncome income) {
        if (income == null) {
            return BigDecimal.ZERO;
        }
        return income.rent().add(income.mgmtFee());
    }

    // 계약 하나의 수입이 지난달보다 얼마나 바뀌었는지 구한다. 늘었으면 플러스, 줄었으면 마이너스다.
    BigDecimal changeOf(ContractMonthIncome previous, ContractMonthIncome current) {
        return totalOf(current).subtract(totalOf(previous));
    }

    // 지난달과 이번 달 계약을 번호로 짝지어, 금액이 바뀐 계약마다 원인을 하나씩 만든다.
    List<NoiDriverItem> contractItems(
            Long kpiId,
            List<ContractMonthIncome> previousIncomes,
            List<ContractMonthIncome> currentIncomes
    ) {
        // 두 목록을 계약별 객체 형태의 Map으로 바꾼다.
        Map<Long, ContractMonthIncome> previousByIds = previousIncomes.stream()
                .collect(Collectors.toMap(ContractMonthIncome::contractId, Function.identity()));
        Map<Long, ContractMonthIncome> currentByIds = currentIncomes.stream()
                .collect(Collectors.toMap(ContractMonthIncome::contractId, Function.identity()));
        // 계약번호를 한데 모은다.
        Set<Long> contractIds = new TreeSet<>(previousByIds.keySet());
        contractIds.addAll(currentByIds.keySet());

        List<NoiDriverItem> items = new ArrayList<>();
        for (Long contractId : contractIds) {
            ContractMonthIncome previous = previousByIds.get(contractId);
            ContractMonthIncome current = currentByIds.get(contractId);
            var change = changeOf(previous, current);
            if (change.signum() == 0) {
                continue;
            }
            items.add(NoiDriverItem.ofContract(kpiId, classify(previous, current), contractId, change));
        }

        return items;
    }

    // 운영비 항목마다 지난달과 비교해 원인을 만든다. 비용이 늘면 NOI가 줄어드므로 금액은 마이너스다.
    List<NoiDriverItem> expenseItems(
            Long kpiId,
            Map<Long, BigDecimal> previousExpenses,
            Map<Long, BigDecimal> currentExpenses
    ) {
        Set<Long> contractIds = new TreeSet<>(previousExpenses.keySet());
        contractIds.addAll(currentExpenses.keySet());

        List<NoiDriverItem> items = new ArrayList<>();
        for (Long contractId : contractIds) {
            BigDecimal previous = previousExpenses.getOrDefault(contractId, BigDecimal.ZERO);
            BigDecimal current = currentExpenses.getOrDefault(contractId, BigDecimal.ZERO);
            var change = previous.subtract(current);
            if (change.signum() == 0) {
                continue;
            }
            items.add(NoiDriverItem.ofExpense(kpiId, contractId, change));
        }

        return items;
    }
}
