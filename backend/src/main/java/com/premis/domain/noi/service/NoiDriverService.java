package com.premis.domain.noi.service;
/*
 * 1231_김암_NOI 변동 원인 분해 서비스 구현
 * */

import com.premis.domain.billing.service.BillingCalculator;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractTermRepository;
import com.premis.domain.noi.dto.ContractMonthIncome;
import com.premis.domain.noi.entity.BuildingMonthKpi;
import com.premis.domain.noi.entity.NoiDriverItem;
import com.premis.domain.noi.repository.BuildingMonthKpiRepository;
import com.premis.domain.noi.repository.MonthlyKpiAggregationRepository;
import com.premis.domain.noi.repository.MonthlyKpiAggregationRepository.ContractIncomeProjection;
import com.premis.domain.noi.repository.MonthlyKpiAggregationRepository.CategoryExpenseProjection;
import com.premis.domain.noi.repository.NoiDriverItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NoiDriverService {

    private final MonthlyKpiAggregationRepository monthlyKpiAggregationRepository;
    private final ContractTermRepository contractTermRepository;
    private final NoiDriverCalculator noiDriverCalculator;
    private final NoiDriverItemRepository noiDriverItemRepository;
    private final BuildingMonthKpiRepository buildingMonthKpiRepository;

    // 계약 하나의 한 달 수입에 계약 기간과 렌트프리 일수를 붙인다.
    private ContractMonthIncome toMonthIncome(
            ContractIncomeProjection income,
            List<ContractTerm> terms,
            YearMonth month
    ) {
        long coveredDays = 0;
        long rentFreeDays = 0;
        for (ContractTerm term : terms) {
            coveredDays += BillingCalculator.countDays(term.getStartDate(), term.getEndDate(), month);
            if (term.getRentFreeStart() == null) {
                continue;
            }
            rentFreeDays += BillingCalculator.countDays(term.getRentFreeStart(), term.getRentFreeEnd(), month);
        }
        boolean fullMonth = coveredDays == month.lengthOfMonth();
        return new ContractMonthIncome(
                income.getContractId(),
                income.getRent(),
                income.getMgmtFee(),
                fullMonth,
                (int) rentFreeDays);
    }

    // 건물의 한달 수입을 계약 별로 모은다.
    private List<ContractMonthIncome> findMonthIncomes(Long buildingId, YearMonth month) {
        List<ContractIncomeProjection> contractByIncomes = monthlyKpiAggregationRepository.findContractIncomes(buildingId, month.atDay(1));
        List<Long> contractIds = contractByIncomes.stream()
                .map(ContractIncomeProjection::getContractId)
                .toList();
        var terms = contractTermRepository.findByContractIdInOrderByStartDateAsc(contractIds);
        Map<Long, List<ContractTerm>> termByContractId = terms.stream()
                .collect(Collectors.groupingBy(ContractTerm::getContractId));
        List<ContractMonthIncome> contractMonthIncomes = new ArrayList<>();
        for (ContractIncomeProjection income : contractByIncomes) {
            var monthIncome = toMonthIncome(income, termByContractId.getOrDefault(income.getContractId(), List.of()), month);
            contractMonthIncomes.add(monthIncome);
        }
        return contractMonthIncomes;
    }

    // 건물의 한 달 운영비를 항목번호로 찾을 수 있게 모은다.
    private Map<Long, BigDecimal> findMonthExpenses(Long buildingId, YearMonth month) {
        return monthlyKpiAggregationRepository.findCategoryExpense(buildingId, month.atDay(1))
                .stream()
                .collect(Collectors.toMap(CategoryExpenseProjection::getCategoryId, CategoryExpenseProjection::getAmount));
    }

    // 건물 하나의 전월 대비 NOI증감을 계약, 운영비 항목, 기타 수입별 원인으로 나눈다.
    private List<NoiDriverItem> createItems(BuildingMonthKpi current, BuildingMonthKpi previous) {
        var buildingId = current.getBuildingId();
        var kpiId = current.getId();
        var currentMonth = YearMonth.from(current.getMonth());
        var previousMonth = YearMonth.from(previous.getMonth());

        var items = new ArrayList<NoiDriverItem>();
        items.addAll(
                noiDriverCalculator.contractItems(kpiId, findMonthIncomes(buildingId, previousMonth), findMonthIncomes(buildingId, currentMonth))
        );
        items.addAll(
                noiDriverCalculator.expenseItems(kpiId,
                        findMonthExpenses(buildingId, previousMonth),
                        findMonthExpenses(buildingId, currentMonth))
        );

        var otherIncomeChange = current.getOtherIncome().subtract(previous.getOtherIncome());
        if (otherIncomeChange.signum() != 0) {
            items.add(NoiDriverItem.ofOtherIncome(kpiId, otherIncomeChange));
        }
        return items;
    }

    // 건물 하나의 원인을 저장한다. 원인 합계가 NOI증감과 다르면 저장하지 않고 오류를 남긴다.
    private void saveDrivers(BuildingMonthKpi current) {
        noiDriverItemRepository.deleteByKpiId(current.getId());
        if (!current.getComparable()) {
            return;
        }

        var previous = buildingMonthKpiRepository.findByBuildingIdAndMonth(current.getBuildingId(), current.getMonth().minusMonths(1)).orElseThrow();
        var items = createItems(current, previous);
        var total = items.stream().map(NoiDriverItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(current.getNoiChange()) != 0) {
            log.error("NOI 원인 합계가 총 증감과 다릅니다. 건물={}, 월={}, 원인합계={}, 총증감={}",
                    current.getBuildingId(),
                    current.getMonth(),
                    total,
                    current.getNoiChange());
            return;
        }
        noiDriverItemRepository.saveAll(items);
    }

    // 해당 월 모든 건물의 원인을 저장한다.
    @Transactional
    public void saveAllDrivers(YearMonth targetMonth) {
        buildingMonthKpiRepository.findAllByMonth(targetMonth.atDay(1))
                .forEach(this::saveDrivers);
    }
}
