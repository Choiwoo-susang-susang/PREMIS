package com.premis.domain.noi.service;

/*
 1216_김암_NOI 계산과 공실률·점유율의 경계값, 반올림 및 면적 검증을 확인하는 단위 테스트 구현
 1217_김암_호실 수 기준 공실률과 면적 기준 점유율을 구분해 검증
 1229_김암_최근 월마감 배치가 성공한 월만 확정할 수 있는지 검증 추가
 */

import com.premis.batch.admin.BatchJobType;
import com.premis.batch.admin.BatchRun;
import com.premis.batch.admin.BatchRunRepository;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.domain.noi.dto.MonthlyKpiInput;
import com.premis.domain.noi.entity.BuildingMonthKpi;
import com.premis.domain.noi.entity.MonthClose;
import com.premis.domain.noi.entity.MonthCloseStatus;
import com.premis.domain.noi.repository.BuildingMonthKpiRepository;
import com.premis.domain.noi.repository.MonthCloseRepository;
import com.premis.domain.noi.repository.MonthlyKpiAggregationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Period;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class NoiServiceTest {

    @Mock
    private BuildingMonthKpiRepository buildingMonthKpiRepository;
    @Mock
    private MonthlyKpiAggregationRepository monthlyKpiAggregationRepository;

    @Mock
    private BuildingRepository buildingRepository;

    @Mock
    private MonthClose monthClose;

    @Mock
    private MonthCloseRepository monthCloseRepository;

    @Mock
    private BatchRunRepository batchRunRepository;
    @InjectMocks
    private NoiService noiService;

    // 단건 조회와 기간 조회의 전대 손익이 같고, 값을 알 수 없으면 null인지 확인한다. (NOI, 지급액, 운영비 등록 여부, 기대 손익)
    @ParameterizedTest
    @CsvSource({
            "900,700,true,200",
            "700,700,true,0",
            "500,700,true,-200",
            "900,0,true,900",
            "900,,true,",
            ",700,true,",
            "900,700,false,",
            "900,700,,"
    })
    void returnsSameProfitForSingleAndMonthlyQueries(
            BigDecimal noi, BigDecimal payment, Boolean registered, BigDecimal expected
    ) {
        var month = YearMonth.of(2026, 12);
        var date = month.atDay(1);
        var kpi = BuildingMonthKpi.builder()
                .buildingId(1L).month(date).totalUnits(10).vacantUnits(2)
                .noi(noi).masterLeaseRegistered(payment != null)
                .leasePayment(payment).expenseRegistered(registered)
                .build();
        when(buildingMonthKpiRepository.findByBuildingIdAndMonth(1L, date))
                .thenReturn(Optional.of(kpi));
        when(buildingMonthKpiRepository.findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(1L, date, date))
                .thenReturn(List.of(kpi));

        var response = noiService.getNoiResponse(1L, date);
        assertThat(response.noi()).isEqualTo(noi);
        assertThat(response.leasePayment()).isEqualTo(payment);
        assertThat(response.subleaseProfit()).isEqualTo(expected);
        assertThat(response.vacancyRate()).isEqualByComparingTo("20");
        assertThat(noiService.getKpis(1L, month, month)).containsExactly(response);
    }

    // 운영비가 임대료와 관리비의 합보다 크면 월간 NOI는 음수다.
    @Test
    void returnsNegativeNoiWhenExpensesExceedIncome() {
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
        BigDecimal rentalIncome, managementFee, operatingExpense;
        rentalIncome = BigDecimal.valueOf(100000);
        managementFee = BigDecimal.valueOf(200000);
        operatingExpense = BigDecimal.valueOf(0);

        BigDecimal result = noiService.calculateNoi(rentalIncome, managementFee, operatingExpense);
        assertThat(result).isEqualByComparingTo("300000");
    }

    // 총수익과 운영비가 같으면 NOI는 0원이다.
    @Test
    void returnsZeroNoiWhenIncomeEqualsExpenses() {
        BigDecimal rentalIncome, managementFee, operatingExpense;
        rentalIncome = BigDecimal.valueOf(100000);
        managementFee = BigDecimal.valueOf(200000);
        operatingExpense = BigDecimal.valueOf(300000);

        BigDecimal result = noiService.calculateNoi(rentalIncome, managementFee, operatingExpense);
        assertThat(result).isEqualByComparingTo("0");
    }

    // 10실 중 빈 1실이 전체 면적의 20%를 차지해도 호실 기준 공실률은 10%다.
    @Test
    void calculatesVacancyByUnitCountAndOccupancyByArea() {
        assertThat(noiService.calculateVacancyRate(10, 1)).isEqualByComparingTo("10.00");
        assertThat(noiService.calculateOccupancyRate(BigDecimal.valueOf(100), BigDecimal.valueOf(80)))
                .isEqualByComparingTo("80.00");
    }

    // 면적 기준 점유율은 소수로 입력한 면적을 그대로 사용한다.
    @Test
    void calculatesOccupancyRateForFractionalAreas() {
        BigDecimal result = noiService.calculateOccupancyRate(
                new BigDecimal("1500.5"), new BigDecimal("1200.4"));

        assertThat(result).isEqualByComparingTo("80.00");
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
        BigDecimal result = noiService.calculateNoiChange(currentNoi, previousNoi);
        assertThat(result).isEqualByComparingTo(expected);
    }

    // 공실이 없거나 전부 비어 있는 경우와 소수점 둘째 자리 반올림을 검증한다.
    @ParameterizedTest
    @CsvSource({
            "10, 0, 0.00",
            "10, 10, 100.00",
            "10, 2, 20.00",
            "3, 1, 33.33",
            "3, 2, 66.67",
            "32, 1, 3.13",
            "4, 1, 25.00",
            "2, 1, 50.00"
    })
    void calculatesVacancyRateByUnitCount(int totalUnits, int vacantUnits, BigDecimal expected) {
        BigDecimal result = noiService.calculateVacancyRate(totalUnits, vacantUnits);

        assertThat(result).isEqualTo(expected);
    }


    // 평범한 값, 반올림, 100% 초과를 검증한다.
    @ParameterizedTest
    @CsvSource({
            "70000000, 10000000, 100000000, 80.00",
            "20000000, 0, 30000000, 66.67",
            "90000000, 20000000, 100000000, 110.00"
    })
    void calculatesBreakevenOccupancyByAmounts (
            BigDecimal leasePayment,
            BigDecimal operatingExpense,
            BigDecimal fullOccupancyIncome,
            BigDecimal expected)
    {
        var result = noiService.calculateBreakevenOccupancy(leasePayment, operatingExpense, fullOccupancyIncome);
        assertThat(result).isEqualTo(expected);
    }

    // 만실 수입이 0이거나 임대인 지급액을 모르면 null을 반환한다.
    @ParameterizedTest
    @CsvSource({
            "70000000, 10000000, 0",
            ", 10000000, 100000000"
    })
    void returnsNullBreakevenOccupancyWhenAmountIsUnknown(
            BigDecimal leasePayment,
            BigDecimal operatingExpense,
            BigDecimal fullOccupancyIncome
    )
    {
        var result = noiService.calculateBreakevenOccupancy(leasePayment, operatingExpense, fullOccupancyIncome);
        assertThat(result).isNull();
    }

    // 달마다 실제 일수로 나눠 누적 손실을 구한다. (목표 임대료, 공실 시작일, 기준일, 기대 손실)
    // 월말까지, 기준일이 월 중간, 원 미만 버림, 한 달 안, 하루, 해를 넘긴 공실, 목표 임대료 미입력 순서다.
    @ParameterizedTest
    @CsvSource({
            "3000000, 2026-11-16, 2026-12-31, 4500000",
            "3000000, 2026-11-16, 2026-12-10, 2467741",
            "1000000, 2026-10-21, 2026-12-10, 1677418",
            "3100000, 2026-12-05, 2026-12-20, 1600000",
            "3100000, 2026-12-10, 2026-12-10, 100000",
            "3100000, 2026-12-22, 2027-01-10, 2000000",
            "0, 2026-11-16, 2026-12-31, 0"
    })
    void calculatesCumulativeVacancyLossByActualDays(
            BigDecimal targetRent,
            LocalDate vacantSince,
            LocalDate baseDate,
            BigDecimal expected
    ) {
        var result = noiService.calculateCumulativeVacancyLoss(targetRent, vacantSince, baseDate);
        assertThat(result).isEqualByComparingTo(expected);
    }

    // 공실 시작일이 없으면(임대 중이면) 계산할 손실이 없으므로 null을 반환한다.
    @Test
    void returnsNullCumulativeVacancyLossWhenUnitIsNotVacant() {
        var result = noiService.calculateCumulativeVacancyLoss(BigDecimal.valueOf(3_000_000), null, LocalDate.of(2026, 12, 31));
        assertThat(result).isNull();
    }

    // 전체 호실 수가 양수가 아니거나 공실 수가 유효 범위를 벗어나면 예외가 발생한다.
    @ParameterizedTest
    @CsvSource({"0, 0", "-1, 0", "10, -1", "10, 11"})
    void rejectsInvalidUnitCounts(int totalUnits, int vacantUnits) {

        assertThatThrownBy(() -> noiService.calculateVacancyRate(totalUnits, vacantUnits))
                .isInstanceOf(IllegalArgumentException.class);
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
        assertThatThrownBy(() -> noiService.calculateOccupancyRate(totalArea, occupiedArea))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(expectedMessage);
    }

    // 운영비가 0원이어도 두 달 모두 등록했을 때만 NOI를 비교할 수 있다.
    @ParameterizedTest
    @CsvSource({
            "true, true, true",
            "false, true, false",
            "true, false, false",
            "false, false, false",
            ", true, false",
            "true, , false"
    })
    void comparesNoiOnlyWhenBothExpensesAreRegistered(
            Boolean currentRegistered, Boolean previousRegistered, boolean expected
    ) {
        BuildingMonthKpi current = kpiWithZeroExpense(currentRegistered);
        BuildingMonthKpi previous = kpiWithZeroExpense(previousRegistered);

        assertThat(noiService.isComparable(current, previous)).isEqualTo(expected);
    }

    // 당월 또는 전월 KPI 자체가 없으면 비교할 수 없다.
    @Test
    void rejectsComparisonWhenMonthlyKpiIsMissing() {
        BuildingMonthKpi registered = kpiWithZeroExpense(true);

        assertThat(noiService.isComparable(null, registered)).isFalse();
        assertThat(noiService.isComparable(registered, null)).isFalse();
        assertThat(noiService.isComparable(null, null)).isFalse();
    }

    // 운영비가 0원이고 등록 여부만 다른 KPI를 만든다.
    private BuildingMonthKpi kpiWithZeroExpense(Boolean registered) {
        return BuildingMonthKpi.builder()
                .operatingExpense(BigDecimal.ZERO)
                .expenseRegistered(registered)
                .build();
    }

    // 건물 ID와 월에 해당하는 KPI를 조회한다.
    @Test
    void getBuildingMonthKpiSuccessfully() {
        // given
        Long buildingId = 1L;
        LocalDate month = LocalDate.of(2026, 12, 1);

        BuildingMonthKpi kpi = BuildingMonthKpi.builder()
                .buildingId(buildingId)
                .month(month)
                .build();

        Mockito.when(buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, month))
                .thenReturn(Optional.of(kpi));
        // when
        BuildingMonthKpi result = noiService.getBuildingMonthKpi(buildingId, month);
        // then
        assertThat(result).isSameAs(kpi);
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(buildingId, month);
    }

    // 건물 ID와 월에 해당하는 KPI가 없으면 예외를 발생시킨다.
    @Test
    void getBuildingMonthKpiFailed() {
        // given
        Long buildingId = 2L;
        LocalDate month = LocalDate.of(2025, 12, 3);

        Mockito.when(buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, month))
                .thenReturn(Optional.empty());

        // when
        assertThatThrownBy(() -> noiService.getBuildingMonthKpi(buildingId, month))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("해당월의 KPI가 없습니다.");

        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(buildingId, month);
    }

    // 기간별 조회 성공
    @Test
    void getBuildingMonthKpisSuccessfully() {
        // given
        Long buildingId = 1L;
        LocalDate startMonth = LocalDate.of(2026, 9, 1);
        LocalDate endMonth = LocalDate.of(2026, 12, 1);
        List<BuildingMonthKpi> kpis = startMonth
                .datesUntil(endMonth.plusMonths(1), Period.ofMonths(1))
                .map(month -> createKpi(buildingId, month))
                .toList();

        Mockito.when(buildingMonthKpiRepository.findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(
                buildingId,
                startMonth,
                endMonth
        )).thenReturn(kpis);

        // when
        var result = noiService.getBuildingMonthKpis(buildingId, startMonth, endMonth);
        // then
        assertThat(result).containsExactlyElementsOf(kpis);

    }

    // 건물과 월만 채운 KPI를 만든다.
    private BuildingMonthKpi createKpi(
            Long buildingId,
            LocalDate month
    ) {
        return BuildingMonthKpi.builder()
                .buildingId(buildingId)
                .month(month)
                .build();
    }

    // 데이터가 없으면 빈리스트

    @Test
    void returnsEmptyListWhenNoKpisExist() {
        // given
        var buildingId = 1L;
        var startMonth = LocalDate.of(2026, 1, 1);
        var endMonth = LocalDate.of(2026, 3, 1);
        Mockito.when(buildingMonthKpiRepository
                        .findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(buildingId, startMonth, endMonth))
                .thenReturn(List.of());

        var result = noiService.getBuildingMonthKpis(buildingId, startMonth, endMonth);

        assertThat(result).isEmpty();
        verify(buildingMonthKpiRepository).findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(buildingId, startMonth, endMonth);
    }

    // 시작 월이 종료 월보다 늦으면 예외가 발생하고 DB를 조회하지 않는다.
    @Test
    void throwsExceptionWhenStartMonthIsAfterEndMonth() {
        // given
        var buildingId = 1L;
        var startMonth = LocalDate.of(2026, 3, 1);
        var endMonth = LocalDate.of(2026, 1, 1);

        assertThatThrownBy(() -> noiService.getBuildingMonthKpis(buildingId, startMonth, endMonth))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_MONTH_RANGE));

        verifyNoInteractions(buildingMonthKpiRepository);

    }

    // 시작 월과 종료 월이 같으면 해당 월만 조회한다.
    @Test
    void allowsSameStartAndEndMonth() {
        // given
        var buildingId = 1L;
        var month = LocalDate.of(2026, 3, 1);
        var kpis = List.of(createKpi(buildingId, month));

        Mockito.when(buildingMonthKpiRepository.findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(buildingId, month, month)).thenReturn(kpis);
        // when
        var result = noiService.getBuildingMonthKpis(buildingId, month, month);
        // then
        assertThat(result).hasSize(1).containsExactlyElementsOf(kpis);
        verify(buildingMonthKpiRepository).findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(buildingId, month, month);
    }

    // 전월 대비 NOI가 증가하면 양수, 감소하면 음수, 같으면 0원을 반환한다.
    @ParameterizedTest
    @CsvSource({
            "10000000, 8000000, 2000000",
            "8000000, 10000000, -2000000",
            "8000000, 8000000, 0"
    })
    void returnsNoiChange(
            BigDecimal currentNoi,
            BigDecimal previousNoi,
            BigDecimal expected
    ) {
        // 기존 증가 테스트 활용

        var buildingId = 1L;
        var month = LocalDate.of(2026, 3, 1);
        var currentMonth = BuildingMonthKpi
                .builder()
                .buildingId(buildingId)
                .month(month)
                .noi(currentNoi)
                .expenseRegistered(true)
                .build();
        var previousMonth = BuildingMonthKpi
                .builder()
                .buildingId(buildingId)
                .month(month.minusMonths(1))
                .noi(previousNoi)
                .expenseRegistered(true)
                .build();

        Mockito.when(buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, month)).thenReturn(Optional.of(currentMonth));
        Mockito.when(buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, month.minusMonths(1))).thenReturn(Optional.of(previousMonth));

        // when
        var result = noiService.getNoiChange(buildingId, month);

        // then
        assertThat(result).isPresent().hasValue(expected);
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(buildingId, month);
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(buildingId, month.minusMonths(1));
    }

    // 전월 KPI가 존재하지 않으면 증감액을 반환하지 않는다.
    @Test
    void returnsEmptyWhenPreviousKpiDoesNotExist() {
        var buildingId = 1L;
        var month = LocalDate.of(2026, 3, 1);
        var currentNoi = BigDecimal.valueOf(2_000_000);
        var currentMonth = BuildingMonthKpi
                .builder()
                .buildingId(buildingId)
                .month(month)
                .noi(currentNoi)
                .expenseRegistered(true)
                .build();

        Mockito.when(buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, month)).thenReturn(Optional.of(currentMonth));
        Mockito.when(buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, month.minusMonths(1))).thenReturn(Optional.empty());
        // when
        var result = noiService.getNoiChange(buildingId, month);

        // then
        assertThat(result).isEmpty();
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(buildingId, month);
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(buildingId, month.minusMonths(1));
    }

    // 당월 KPI가 존재하지 않으면 예외가 발생한다.
    @Test
    void throwsExceptionWhenCurrentKpiDoesNotExist() {
        var buildingId = 1L;
        var month = LocalDate.of(2026, 3, 1);

        Mockito.when(buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, month)).thenReturn(Optional.empty());
        // when
        assertThatThrownBy(() ->
                noiService.getNoiChange(buildingId, month))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("해당월의 KPI가 없습니다.");
    }

    // 당월 또는 전월 운영비가 미등록이면 증감액을 반환하지 않는다.
    @ParameterizedTest
    @CsvSource({
            "true, false",
            "false, true",
            "false, false"
    })
    void returnsEmptyWhenExpenseIsNotRegistered(
            boolean currentRegistered,
            boolean previousRegistered
    ) {
        // given

        var buildingId = 1L;
        var month = LocalDate.of(2026, 3, 1);
        var currentNoi = BigDecimal.valueOf(2_000_000);
        var currentMonthKpi = BuildingMonthKpi
                .builder()
                .buildingId(buildingId)
                .month(month)
                .noi(currentNoi)
                .expenseRegistered(currentRegistered)
                .build();

        var previousNoi = BigDecimal.valueOf(1_000_000);
        var previousMonthKpi = BuildingMonthKpi
                .builder()
                .buildingId(buildingId)
                .month(month.minusMonths(1))
                .noi(previousNoi)
                .expenseRegistered(previousRegistered)
                .build();

        Mockito.when(buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, month)).thenReturn(Optional.of(currentMonthKpi));
        Mockito.when(buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, month.minusMonths(1))).thenReturn(Optional.of(previousMonthKpi));
        // when
        var result = noiService.getNoiChange(buildingId, month);
        // then
        assertThat(result).isEmpty();
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(buildingId, month);
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(buildingId, month.minusMonths(1));
    }

    // 1월 조회 시 전년도 12월의 NOI와 비교한다.
    @Test
    void comparesJanuaryWithPreviousDecember() {
        // given
        var buildingId = 1L;
        var january = LocalDate.of(2026, 1, 1);
        var december = LocalDate.of(2025, 12, 1);

        var currentKpi = BuildingMonthKpi.builder()
                .buildingId(buildingId)
                .month(january)
                .noi(BigDecimal.valueOf(10_000_000))
                .expenseRegistered(true)
                .build();
        var previousKpi = BuildingMonthKpi.builder()
                .buildingId(buildingId)
                .month(december)
                .noi(BigDecimal.valueOf(8_000_000))
                .expenseRegistered(true)
                .build();

        Mockito.when(buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, january))
                .thenReturn(Optional.of(currentKpi));
        Mockito.when(buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, december))
                .thenReturn(Optional.of(previousKpi));

        // when
        var result = noiService.getNoiChange(buildingId, january);

        // then
        assertThat(result).hasValue(BigDecimal.valueOf(2_000_000));
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(buildingId, january);
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(buildingId, december);
    }

    // 건물 ID를 지정하면 해당 건물의 월별 KPI와 공실률을 반환한다.
    @Test
    void returnsKpisForSpecificBuilding() {
        // given
        var buildingId = 1L;
        var fromMonth = YearMonth.of(2026, 1);
        var toMonth = YearMonth.of(2026, 2);

        var fromKpi = BuildingMonthKpi
                .builder()
                .buildingId(buildingId)
                .month(fromMonth.atDay(1))
                .totalUnits(10)
                .vacantUnits(2)
                .build();
        var toKpi = BuildingMonthKpi
                .builder()
                .buildingId(buildingId)
                .month(toMonth.atDay(1))
                .totalUnits(10)
                .vacantUnits(1)
                .build();

        var kpis = List.of(fromKpi, toKpi);

        Mockito.when(buildingMonthKpiRepository.findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(buildingId, fromMonth.atDay(1), toMonth.atDay(1))).thenReturn(kpis);

        // when
        var result = noiService.getKpis(buildingId, fromMonth, toMonth);
        // then
        assertThat(result).hasSize(2);
        assertThat(result.get(0).buildingId()).isEqualTo(buildingId);
        assertThat(result.get(0).month()).isEqualTo(fromMonth.atDay(1));
        assertThat(result.get(0).vacancyRate()).isEqualByComparingTo("20");
        assertThat(result.get(1).vacancyRate()).isEqualByComparingTo("10");
        verify(buildingMonthKpiRepository).findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(buildingId, LocalDate.from(fromMonth.atDay(1)), LocalDate.from(toMonth.atDay(1)));
    }

    // 전체 건물 기간별 조회 테스트
    @Test
    void returnsKpisForAllBuildings() {
        // given
        var fromMonth = YearMonth.of(2026, 1);
        var toMonth = YearMonth.of(2026, 3);
        var january = fromMonth.atDay(1);
        var february = LocalDate.of(2026, 2, 1);
        var march = toMonth.atDay(1);
        var firstKpi = createKpi(1L, january, 10, 2);
        var secondKpi = createKpi(2L, february, 20, 1);
        var thirdKpi = createKpi(3L, march, 20, 3);

        when(buildingMonthKpiRepository.findAllByMonthBetweenOrderByMonthAsc(january, march))
                .thenReturn(List.of(firstKpi, secondKpi, thirdKpi));

        // when
        var result = noiService.getKpis(null, fromMonth, toMonth);

        // then
        assertThat(result).hasSize(3);
        assertThat(result).extracting(kpi -> kpi.buildingId()).containsExactly(1L, 2L, 3L);
        assertThat(result).extracting(kpi -> kpi.month()).containsExactly(january, february, march);
        assertThat(result.get(0).vacancyRate()).isEqualByComparingTo("20");
        assertThat(result.get(1).vacancyRate()).isEqualByComparingTo("5");
        assertThat(result.get(2).vacancyRate()).isEqualByComparingTo("15");
        verify(buildingMonthKpiRepository).findAllByMonthBetweenOrderByMonthAsc(january, march);
    }

    // 공실률을 계산할 수 있도록 호실 수까지 채운 KPI를 만든다.
    private BuildingMonthKpi createKpi(
            Long buildingId,
            LocalDate month,
            int totalUnit,
            int vacantUnit
    ) {
        return BuildingMonthKpi.builder()
                .buildingId(buildingId)
                .month(month)
                .totalUnits(totalUnit)
                .vacantUnits(vacantUnit)
                .build();
    }

    // 전체 건물 조회에서 기간 내 KPI가 없으면 빈 목록을 반환한다.
    @Test
    void returnsEmptyListWhenNoKpisFound() {
        // given
        var fromMonth = YearMonth.of(2026, 1);
        var toMonth = YearMonth.of(2026, 2);
        var january = fromMonth.atDay(1);
        var february = toMonth.atDay(1);
        Mockito.when(buildingMonthKpiRepository.findAllByMonthBetweenOrderByMonthAsc(january, february)).thenReturn(List.of());


        // when
        var result = noiService.getKpis(null, fromMonth, toMonth);
        // then
        assertThat(result).isEmpty();
        verify(buildingMonthKpiRepository).findAllByMonthBetweenOrderByMonthAsc(january, february);
    }

    // 시작월이 종료월보다 늦으면 저장소를 조회하기 전에 예외를 던진다.
    @Test
    void rejectsReversedMonthRangeForKpis() {
        // given
        var fromMonth = YearMonth.of(2026, 2);
        var toMonth = YearMonth.of(2026, 1);

        // when & then
        assertThatThrownBy(() -> noiService.getKpis(null, fromMonth, toMonth))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_MONTH_RANGE));
        verifyNoInteractions(buildingMonthKpiRepository);
    }

    // 시작월과 종료월이 같으면 해당 월의 여러 건물을 모두 반환한다.
    @Test
    void returnsKpisForAllBuildingsInSameMonth() {
        // given
        var month = YearMonth.of(2026, 2);
        var firstDay = month.atDay(1);
        var firstKpi = createKpi(1L, firstDay, 10, 2);
        var secondKpi = createKpi(2L, firstDay, 20, 1);
        when(buildingMonthKpiRepository.findAllByMonthBetweenOrderByMonthAsc(firstDay, firstDay))
                .thenReturn(List.of(firstKpi, secondKpi));

        // when
        var result = noiService.getKpis(null, month, month);

        // then
        assertThat(result).extracting(kpi -> kpi.buildingId()).containsExactlyInAnyOrder(1L, 2L);
        assertThat(result).allSatisfy(kpi -> assertThat(kpi.month()).isEqualTo(firstDay));
        verify(buildingMonthKpiRepository).findAllByMonthBetweenOrderByMonthAsc(firstDay, firstDay);
    }

    // 기타수입을 포함한 월별 KPI를 생성하고, 전월 비교와 저장은 수행하지 않는다.
    @Test
    void createsMonthlyKpiFromInput() {
        // given
        var input = monthlyKpiInput();

        // when
        var result = noiService.createMonthlyKpi(input);

        // then
        assertThat(result.getBuildingId()).isEqualTo(input.buildingId());
        assertThat(result.getMonth()).isEqualTo(input.month());
        assertThat(result.getRentIncome()).isEqualByComparingTo(input.rentIncome());
        assertThat(result.getMgmtIncome()).isEqualByComparingTo(input.mgmtIncome());
        assertThat(result.getOtherIncome()).isEqualByComparingTo(input.otherIncome());
        assertThat(result.getOperatingExpense()).isEqualByComparingTo(input.operatingExpense());
        assertThat(result.getNoi()).isEqualByComparingTo("9500000");
        assertThat(result.getLeasePayment()).isEqualByComparingTo(input.leasePayment());
        assertThat(result.getSubleaseProfit()).isEqualByComparingTo("2500000");
        assertThat(result.getTotalUnits()).isEqualTo(10);
        assertThat(result.getVacantUnits()).isEqualTo(2);
        assertThat(result.getExpenseRegistered()).isTrue();
        assertThat(result.getMasterLeaseRegistered()).isTrue();
        assertThat(result.getComparable()).isFalse();
        assertThat(result.getNoiChange()).isNull();
        assertThat(result.getId()).isNull();
        verifyNoInteractions(buildingMonthKpiRepository);
    }

    // 중복이 없으면 새 KPI를 한 번 저장하고 저장소가 반환한 객체를 그대로 돌려준다.
    @Test
    void savesMonthlyKpiSuccessfully() {
        // given
        var input = monthlyKpiInput();
        var savedKpi = BuildingMonthKpi.builder()
                .id(42L)
                .buildingId(input.buildingId())
                .month(input.month())
                .noi(BigDecimal.valueOf(9_500_000))
                .build();
        when(buildingMonthKpiRepository.existsByBuildingIdAndMonth(input.buildingId(), input.month()))
                .thenReturn(false);
        when(buildingMonthKpiRepository.save(any(BuildingMonthKpi.class))).thenReturn(savedKpi);

        // when
        var result = noiService.saveMonthlyKpi(input);

        // then
        assertThat(result).isSameAs(savedKpi);
        verify(buildingMonthKpiRepository).existsByBuildingIdAndMonth(input.buildingId(), input.month());

        // 실제로 save에 전달한 엔티티의 값도 확인한다.
        var captor = ArgumentCaptor.forClass(BuildingMonthKpi.class);
        verify(buildingMonthKpiRepository).save(captor.capture());
        var kpi = captor.getValue();
        assertThat(kpi.getId()).isNull();
        assertThat(kpi.getBuildingId()).isEqualTo(input.buildingId());
        assertThat(kpi.getMonth()).isEqualTo(input.month());
        assertThat(kpi.getNoi()).isEqualByComparingTo("9500000");
    }

    // 같은 건물과 월의 KPI가 이미 있으면 예외를 던지고 저장하지 않는다.
    @Test
    void throwsExceptionWhenMonthlyKpiAlreadyExists() {
        // given
        var input = monthlyKpiInput();
        when(buildingMonthKpiRepository.existsByBuildingIdAndMonth(input.buildingId(), input.month()))
                .thenReturn(true);

        // when & then
        assertThatThrownBy(() -> noiService.saveMonthlyKpi(input))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("이미 입력한 데이터입니다.");

        verify(buildingMonthKpiRepository).existsByBuildingIdAndMonth(input.buildingId(), input.month());
        verify(buildingMonthKpiRepository, never()).save(any());
    }

    // 저장·재집계 테스트에 공통으로 쓰는 입력값. NOI는 9,500,000원이다.
    private MonthlyKpiInput monthlyKpiInput() {
        return new MonthlyKpiInput(
                1L, LocalDate.of(2026, 1, 1),
                BigDecimal.valueOf(10_000_000), BigDecimal.valueOf(2_000_000),
                BigDecimal.valueOf(500_000), BigDecimal.valueOf(3_000_000),
                10, 2, true, BigDecimal.valueOf(7_000_000), true,
                BigDecimal.valueOf(15_000_000), BigDecimal.valueOf(2_000_000), 1
        );
    }

    // 기존 KPI의 식별 정보는 유지하고 금액과 호실 수를 갱신한 뒤 전월 비교 결과를 초기화한다.
    @Test
    void recalculatesMonthlyKpiSuccessfully() {
        // given
        var input = monthlyKpiInput();
        var savedKpi = BuildingMonthKpi.builder()
                .id(42L)
                .buildingId(input.buildingId())
                .month(input.month())
                .rentIncome(BigDecimal.valueOf(8_000_000))
                .mgmtIncome(BigDecimal.valueOf(1_000_000))
                .otherIncome(BigDecimal.ZERO)
                .operatingExpense(BigDecimal.valueOf(2_000_000))
                .noi(BigDecimal.valueOf(7_000_000))
                .totalUnits(8).vacantUnits(1)
                .expenseRegistered(true)
                .masterLeaseRegistered(true)
                .leasePayment(BigDecimal.valueOf(6_000_000))
                .subleaseProfit(BigDecimal.valueOf(1_000_000))
                .comparable(true)
                .noiChange(BigDecimal.valueOf(500_000))
                .build();
        when(buildingMonthKpiRepository.findByBuildingIdAndMonth(input.buildingId(), input.month()))
                .thenReturn(Optional.of(savedKpi));

        // when
        var result = noiService.recalculateMonthlyKpi(input);

        // then
        assertThat(result).isSameAs(savedKpi);
        assertThat(result.getId()).isEqualTo(42L);
        assertThat(result.getBuildingId()).isEqualTo(input.buildingId());
        assertThat(result.getMonth()).isEqualTo(input.month());
        assertThat(result.getRentIncome()).isEqualByComparingTo(input.rentIncome());
        assertThat(result.getMgmtIncome()).isEqualByComparingTo(input.mgmtIncome());
        assertThat(result.getOtherIncome()).isEqualByComparingTo(input.otherIncome());
        assertThat(result.getOperatingExpense()).isEqualByComparingTo(input.operatingExpense());
        assertThat(result.getNoi()).isEqualByComparingTo("9500000");
        assertThat(result.getLeasePayment()).isEqualByComparingTo(input.leasePayment());
        assertThat(result.getSubleaseProfit()).isEqualByComparingTo("2500000");
        assertThat(result.getTotalUnits()).isEqualTo(input.totalUnits());
        assertThat(result.getVacantUnits()).isEqualTo(input.vacantUnits());
        assertThat(result.getComparable()).isFalse();
        assertThat(result.getNoiChange()).isNull();
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(input.buildingId(), input.month());
        verify(buildingMonthKpiRepository, never()).save(any());
    }

    // 재집계할 월의 KPI가 없으면 새 행을 저장하지 않는다.
    @Test
    void rejectsRecalculationWhenKpiIsMissing() {
        var input = monthlyKpiInput();
        when(buildingMonthKpiRepository.findByBuildingIdAndMonth(input.buildingId(), input.month()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> noiService.recalculateMonthlyKpi(input))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("해당월의 KPI가 없습니다.");

        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(input.buildingId(), input.month());
        verify(buildingMonthKpiRepository, never()).save(any());
    }

    // 아래 집계 테스트에서 함께 쓰는 건물과 기준월
    private final Long buildingId = 1L;
    private final YearMonth targetMonth = YearMonth.of(2026, 1);
    private final LocalDate monthStart = targetMonth.atDay(1);
    private final LocalDate monthEnd = targetMonth.atEndOfMonth();

    // 저장소에서 집계한 수입, 비용, 호실 수와 등록 여부가 입력값에 그대로 담긴다.
    @Test
    void aggregatesMonthlyKpi() {
        //given
        var income = mock(MonthlyKpiAggregationRepository.MonthlyIncomeProjection.class);
        when(income.getRentIncome()).thenReturn(BigDecimal.valueOf(10_000_000));
        when(income.getMgmtIncome()).thenReturn(BigDecimal.valueOf(2_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(BigDecimal.valueOf(3_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyIncome(buildingId, monthStart))
                .thenReturn(income);
        when(monthlyKpiAggregationRepository.findMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(BigDecimal.valueOf(4_000_000));
        when(monthlyKpiAggregationRepository.countTotalUnits(buildingId))
                .thenReturn(10L);
        when(monthlyKpiAggregationRepository.countVacantUnits(buildingId, monthEnd))
                .thenReturn(2L);
        when(monthlyKpiAggregationRepository.existsMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(true);
        when(monthlyKpiAggregationRepository.existsMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(true);
        when(monthlyKpiAggregationRepository.findFullOccupancyIncome(buildingId))
                .thenReturn(BigDecimal.valueOf(15_000_000));
        when(monthlyKpiAggregationRepository.findVacancyLoss(buildingId, monthEnd))
                .thenReturn(BigDecimal.valueOf(2_000_000));
        when(monthlyKpiAggregationRepository.countTargetMissingUnits(buildingId))
                .thenReturn(1L);

        // when
        var result = noiService.aggregateMonthlyKpi(buildingId, targetMonth);
        // then
        assertThat(result.buildingId()).isEqualTo(buildingId);
        assertThat(result.month()).isEqualTo(monthStart);
        assertThat(result.rentIncome()).isEqualByComparingTo("10000000");
        assertThat(result.mgmtIncome()).isEqualByComparingTo("2000000");
        assertThat(result.operatingExpense()).isEqualByComparingTo("3000000");
        assertThat(result.leasePayment()).isEqualByComparingTo("4000000");
        assertThat(result.otherIncome()).isZero();
        assertThat(result.totalUnits()).isEqualTo(10);
        assertThat(result.vacantUnits()).isEqualTo(2);
        assertThat(result.expenseRegistered()).isTrue();
        assertThat(result.masterLeaseRegistered()).isTrue();
        assertThat(result.fullOccupancyIncome()).isEqualByComparingTo("15000000");
        assertThat(result.vacancyLoss()).isEqualByComparingTo("2000000");
        assertThat(result.targetMissingUnits()).isEqualTo(1);
    }

    // 운영비가 미등록된 경우 운영비는 0원이고 등록여부는 false이다.
    @Test
    void aggregatesMonthlyKpiWhenOperatingExpenseIsMissing() {
        //given
        var income = mock(MonthlyKpiAggregationRepository.MonthlyIncomeProjection.class);
        when(income.getRentIncome()).thenReturn(BigDecimal.valueOf(10_000_000));
        when(income.getMgmtIncome()).thenReturn(BigDecimal.valueOf(2_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(BigDecimal.ZERO);
        when(monthlyKpiAggregationRepository.findMonthlyIncome(buildingId, monthStart))
                .thenReturn(income);
        when(monthlyKpiAggregationRepository.findMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(BigDecimal.valueOf(4_000_000));
        when(monthlyKpiAggregationRepository.countTotalUnits(buildingId))
                .thenReturn(10L);
        when(monthlyKpiAggregationRepository.countVacantUnits(buildingId, monthEnd))
                .thenReturn(2L);
        when(monthlyKpiAggregationRepository.existsMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(true);
        when(monthlyKpiAggregationRepository.existsMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(false);

        // when
        var result = noiService.aggregateMonthlyKpi(buildingId, targetMonth);
        // then
        assertThat(result.operatingExpense()).isZero();
        assertThat(result.expenseRegistered()).isFalse();
        assertThat(result.masterLeaseRegistered()).isTrue();
    }

    // 임대인 지급액이 미등록된경우 임대인 지급액은 0원이고 등록여부는 false이다.
    @Test
    void aggregatesMonthlyKpiWhenLeasePaymentIsMissing() {
        //given
        var income = mock(MonthlyKpiAggregationRepository.MonthlyIncomeProjection.class);
        when(income.getRentIncome()).thenReturn(BigDecimal.valueOf(10_000_000));
        when(income.getMgmtIncome()).thenReturn(BigDecimal.valueOf(2_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(BigDecimal.valueOf(3_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyIncome(buildingId, monthStart))
                .thenReturn(income);
        when(monthlyKpiAggregationRepository.findMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(BigDecimal.ZERO);
        when(monthlyKpiAggregationRepository.countTotalUnits(buildingId))
                .thenReturn(10L);
        when(monthlyKpiAggregationRepository.countVacantUnits(buildingId, monthEnd))
                .thenReturn(2L);
        when(monthlyKpiAggregationRepository.existsMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(false);
        when(monthlyKpiAggregationRepository.existsMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(true);
        // when
        var result = noiService.aggregateMonthlyKpi(buildingId, targetMonth);
        // then
        assertThat(result.leasePayment()).isZero();
        assertThat(result.masterLeaseRegistered()).isFalse();
        assertThat(result.expenseRegistered()).isTrue();
    }

    // 월별 데이터를 집계한 후 신규 KPI를 저장한다.
    @Test
    void aggregatesAndSavesMonthlyKpi() {
        // given
        var income = mock(MonthlyKpiAggregationRepository.MonthlyIncomeProjection.class);
        when(income.getRentIncome()).thenReturn(BigDecimal.valueOf(10_000_000));
        when(income.getMgmtIncome()).thenReturn(BigDecimal.valueOf(2_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(BigDecimal.valueOf(3_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyIncome(buildingId, monthStart))
                .thenReturn(income);
        when(monthlyKpiAggregationRepository.findMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(BigDecimal.valueOf(4_000_000));
        when(monthlyKpiAggregationRepository.countTotalUnits(buildingId))
                .thenReturn(10L);
        when(monthlyKpiAggregationRepository.countVacantUnits(buildingId, monthEnd))
                .thenReturn(2L);
        when(monthlyKpiAggregationRepository.findFullOccupancyIncome(buildingId))
                .thenReturn(BigDecimal.valueOf(10_000_000));
        when(monthlyKpiAggregationRepository.findVacancyLoss(buildingId, monthEnd))
                .thenReturn(BigDecimal.valueOf(2_000_000));
        when(monthlyKpiAggregationRepository.countTargetMissingUnits(buildingId))
                .thenReturn(1L);
        when(monthlyKpiAggregationRepository.existsMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(true);
        when(monthlyKpiAggregationRepository.existsMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(true);
        when(buildingMonthKpiRepository
                .existsByBuildingIdAndMonth(buildingId, monthStart))
                .thenReturn(false);
        when(buildingMonthKpiRepository.save(any(BuildingMonthKpi.class)))
                .thenAnswer(invocation-> invocation.getArgument(0));

        // when
        var result = noiService.aggregateAndSaveMonthlyKpi(buildingId, targetMonth);

        // then
        assertThat(result.getBuildingId()).isEqualTo(buildingId);
        assertThat(result.getMonth()).isEqualTo(monthStart);
        assertThat(result.getRentIncome()).isEqualByComparingTo("10000000");
        assertThat(result.getMgmtIncome()).isEqualByComparingTo("2000000");
        assertThat(result.getOperatingExpense()).isEqualByComparingTo("3000000");
        assertThat(result.getLeasePayment()).isEqualByComparingTo("4000000");
        assertThat(result.getOtherIncome()).isZero();
        assertThat(result.getTotalUnits()).isEqualTo(10);
        assertThat(result.getVacantUnits()).isEqualTo(2);
        assertThat(result.getExpenseRegistered()).isTrue();
        assertThat(result.getMasterLeaseRegistered()).isTrue();
        assertThat(result.getNoi()).isEqualByComparingTo("9000000");
        assertThat(result.getSubleaseProfit()).isEqualByComparingTo("5000000");
        assertThat(result.getFullOccupancyIncome()).isEqualByComparingTo("10000000");
        assertThat(result.getVacancyLoss()).isEqualByComparingTo("2000000");
        assertThat(result.getTargetMissingUnits()).isEqualTo(1);
        assertThat(result.getBreakevenOccupancy()).isEqualByComparingTo("70.00");
        verify(buildingMonthKpiRepository).existsByBuildingIdAndMonth(buildingId, monthStart);
        verify(buildingMonthKpiRepository).save(any(BuildingMonthKpi.class));
        verify(monthlyKpiAggregationRepository).findMonthlyOperatingExpense(buildingId, monthStart);
        verify(monthlyKpiAggregationRepository).findMonthlyIncome(buildingId, monthStart);
        verify(monthlyKpiAggregationRepository).findMonthlyLeasePayment(buildingId, monthStart);
        verify(monthlyKpiAggregationRepository).countTotalUnits(buildingId);
        verify(monthlyKpiAggregationRepository).countVacantUnits(buildingId, monthEnd);
        verify(monthlyKpiAggregationRepository).existsMonthlyLeasePayment(buildingId, monthStart);
        verify(monthlyKpiAggregationRepository).existsMonthlyOperatingExpense(buildingId, monthStart);
    }

    // 월별 데이터를 재집계하여 기존 KPI를 갱신한다.
    @Test
    void aggregatesAndRecalculatesMonthlyKpi() {

        var income = mock(MonthlyKpiAggregationRepository.MonthlyIncomeProjection.class);
        when(income.getRentIncome()).thenReturn(BigDecimal.valueOf(10_000_000));
        when(income.getMgmtIncome()).thenReturn(BigDecimal.valueOf(2_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(BigDecimal.valueOf(3_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyIncome(buildingId, monthStart))
                .thenReturn(income);
        when(monthlyKpiAggregationRepository.findMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(BigDecimal.valueOf(4_000_000));
        when(monthlyKpiAggregationRepository.countTotalUnits(buildingId))
                .thenReturn(10L);
        when(monthlyKpiAggregationRepository.countVacantUnits(buildingId, monthEnd))
                .thenReturn(2L);
        when(monthlyKpiAggregationRepository.findFullOccupancyIncome(buildingId))
                .thenReturn(BigDecimal.valueOf(10_000_000));
        when(monthlyKpiAggregationRepository.findVacancyLoss(buildingId, monthEnd))
                .thenReturn(BigDecimal.valueOf(2_000_000));
        when(monthlyKpiAggregationRepository.countTargetMissingUnits(buildingId))
                .thenReturn(1L);
        when(monthlyKpiAggregationRepository.existsMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(true);
        when(monthlyKpiAggregationRepository.existsMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(true);
        var existingKpi = BuildingMonthKpi.builder()
                .id(42L)
                .buildingId(buildingId)
                .month(monthStart)
                .noi(BigDecimal.valueOf(7_000_000))
                .build();
        when(buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, monthStart))
                .thenReturn(Optional.of(existingKpi));
        when(buildingMonthKpiRepository
                .findByBuildingIdAndMonth(buildingId, monthStart))
                .thenReturn(Optional.of(existingKpi));
        // when
        var result = noiService.aggregateAndRecalculateMonthlyKpi(buildingId, targetMonth);
        // then
        assertThat(result).isSameAs(existingKpi);
        assertThat(result.getNoi()).isEqualByComparingTo("9000000");
        assertThat(result.getSubleaseProfit()).isEqualByComparingTo("5000000");
        assertThat(result.getFullOccupancyIncome()).isEqualByComparingTo("10000000");
        assertThat(result.getVacancyLoss()).isEqualByComparingTo("2000000");
        assertThat(result.getTargetMissingUnits()).isEqualTo(1);
        assertThat(result.getBreakevenOccupancy()).isEqualByComparingTo("70.00");
        assertThat(result.getOperatingExpense()).isEqualByComparingTo("3000000");
        assertThat(result.getLeasePayment()).isEqualByComparingTo("4000000");
        assertThat(result.getVacantUnits()).isEqualTo(2);
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(buildingId,monthStart);
        verify(buildingMonthKpiRepository, never()).save(any());
        verify(monthlyKpiAggregationRepository).findMonthlyOperatingExpense(buildingId, monthStart);
        verify(monthlyKpiAggregationRepository).findMonthlyIncome(buildingId, monthStart);
        verify(monthlyKpiAggregationRepository).findMonthlyLeasePayment(buildingId, monthStart);
        verify(monthlyKpiAggregationRepository).countTotalUnits(buildingId);
        verify(monthlyKpiAggregationRepository).countVacantUnits(buildingId, monthEnd);
        verify(monthlyKpiAggregationRepository).existsMonthlyLeasePayment(buildingId, monthStart);
        verify(monthlyKpiAggregationRepository).existsMonthlyOperatingExpense(buildingId, monthStart);
    }
    // 집계 후 이미 해당 월의 KPI가 존재하면 예외를 발생시킨다.
    @Test
    void rejectsDuplicateMonthlyKpiAfterAggregation() {

        // given
        var income = mock(MonthlyKpiAggregationRepository.MonthlyIncomeProjection.class); when(income.getRentIncome()).thenReturn(BigDecimal.valueOf(10_000_000));
        when(income.getMgmtIncome()).thenReturn(BigDecimal.valueOf(2_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(BigDecimal.valueOf(3_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyIncome(buildingId, monthStart))
                .thenReturn(income);
        when(monthlyKpiAggregationRepository.findMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(BigDecimal.valueOf(4_000_000));
        when(monthlyKpiAggregationRepository.countTotalUnits(buildingId))
                .thenReturn(10L);
        when(monthlyKpiAggregationRepository.countVacantUnits(buildingId, monthEnd))
                .thenReturn(2L);
        when(monthlyKpiAggregationRepository.existsMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(true);
        when(monthlyKpiAggregationRepository.existsMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(true);
        when(buildingMonthKpiRepository
                .existsByBuildingIdAndMonth(buildingId, monthStart))
                .thenReturn(true);
        // when & then
        assertThatThrownBy(()-> noiService.aggregateAndSaveMonthlyKpi(buildingId, targetMonth))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("이미 입력한 데이터입니다.");
        verify(buildingMonthKpiRepository).existsByBuildingIdAndMonth(buildingId, monthStart);
        verify(buildingMonthKpiRepository, never()).save(any());
    }
    // 집계 후 재집계할 기존 KPI가 없으면 예외를 발생시킨다.
    @Test
    void rejectsRecalculationAfterAggregationWhenKpiIsMissing() {
        // given
        var income = mock(MonthlyKpiAggregationRepository.MonthlyIncomeProjection.class); when(income.getRentIncome()).thenReturn(BigDecimal.valueOf(10_000_000));
        when(income.getMgmtIncome()).thenReturn(BigDecimal.valueOf(2_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(BigDecimal.valueOf(3_000_000));
        when(monthlyKpiAggregationRepository.findMonthlyIncome(buildingId, monthStart))
                .thenReturn(income);
        when(monthlyKpiAggregationRepository.findMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(BigDecimal.valueOf(4_000_000));
        when(monthlyKpiAggregationRepository.countTotalUnits(buildingId))
                .thenReturn(10L);
        when(monthlyKpiAggregationRepository.countVacantUnits(buildingId, monthEnd))
                .thenReturn(2L);
        when(monthlyKpiAggregationRepository.existsMonthlyLeasePayment(buildingId, monthStart))
                .thenReturn(true);
        when(monthlyKpiAggregationRepository.existsMonthlyOperatingExpense(buildingId, monthStart))
                .thenReturn(true);
        when(buildingMonthKpiRepository
                .findByBuildingIdAndMonth(buildingId, monthStart))
                .thenReturn(Optional.empty());
        // When & Then
        assertThatThrownBy(()-> noiService.aggregateAndRecalculateMonthlyKpi(buildingId, targetMonth))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("해당월의 KPI가 없습니다.");
        verify(buildingMonthKpiRepository)
                .findByBuildingIdAndMonth(buildingId,monthStart);
        verify(buildingMonthKpiRepository, never())
                .save(any());
    }
    // 전월 KPI가 존재하면 신규 저장 시 전월 대비 NOI 증감액을 반영한다.
    @Test
    void savesMonthlyKpiWithNoiChangeWhenPreviousKpiExists() {
        var input = monthlyKpiInput();
        var previous = BuildingMonthKpi.builder()
                .buildingId(input.buildingId()).month(input.month().minusMonths(1))
                .noi(BigDecimal.valueOf(7000000))
                .expenseRegistered(true)
                .build();
        when(buildingMonthKpiRepository.findByBuildingIdAndMonth(input.buildingId(), input.month().minusMonths(1)))
                .thenReturn(Optional.of(previous));
        when(buildingMonthKpiRepository.existsByBuildingIdAndMonth(input.buildingId(), input.month()))
                .thenReturn(false);
        when(buildingMonthKpiRepository.save(any(BuildingMonthKpi.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // when
        var result = noiService.saveMonthlyKpi(input);
        // then
        assertThat(result.getComparable()).isTrue();
        assertThat(result.getNoiChange()).isEqualByComparingTo("2500000");
        assertThat(result.getNoi()).isEqualByComparingTo("9500000");
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(input.buildingId(), input.month().minusMonths(1));
        verify(buildingMonthKpiRepository).existsByBuildingIdAndMonth(input.buildingId(), input.month());
        verify(buildingMonthKpiRepository).save(any(BuildingMonthKpi.class));
    }

    // 전월 KPI가 존재하면 재집계 시 전월 대비 NOI 증감액을 갱신한다.
    @Test
    void recalculatesNoiChangeWhenPreviousKpiExists() {
        var input = monthlyKpiInput();
        var previous = BuildingMonthKpi.builder()
                .buildingId(input.buildingId()).month(input.month().minusMonths(1))
                .noi(BigDecimal.valueOf(7000000))
                .expenseRegistered(true)
                .build();
        var existing = BuildingMonthKpi.builder()
                .id(42L)
                .buildingId(input.buildingId()).month(input.month())
                .noi(BigDecimal.valueOf(8000000))
                .expenseRegistered(true)
                .comparable(true)
                .noiChange(BigDecimal.valueOf(1000000))
                .build();
        when(buildingMonthKpiRepository.findByBuildingIdAndMonth(input.buildingId(), input.month().minusMonths(1)))
                .thenReturn(Optional.of(previous));
        when(buildingMonthKpiRepository.findByBuildingIdAndMonth(input.buildingId(), input.month()))
                .thenReturn(Optional.of(existing));

        // when
        var result = noiService.recalculateMonthlyKpi(input);
        // then
        assertThat(result).isSameAs(existing);
        assertThat(result.getComparable()).isTrue();
        assertThat(result.getNoiChange()).isEqualByComparingTo("2500000");
        assertThat(result.getNoi()).isEqualByComparingTo("9500000");
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(input.buildingId(), input.month().minusMonths(1));
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(input.buildingId(), input.month());
        verify(buildingMonthKpiRepository, never()).save(any());
    }

    // 전월 KPI가 없으면 재집계해도 전월과 비교하지 않는다.
    @Test
    void recalculatesNoiChangeWhenPreviousKpiIsMissing() {
        var input = monthlyKpiInput();
        var existing = BuildingMonthKpi.builder()
                .id(42L)
                .buildingId(input.buildingId()).month(input.month())
                .noi(BigDecimal.valueOf(8000000))
                .expenseRegistered(true)
                .comparable(true)
                .noiChange(BigDecimal.valueOf(1000000))
                .build();
        when(buildingMonthKpiRepository.findByBuildingIdAndMonth(input.buildingId(), input.month().minusMonths(1)))
                .thenReturn(Optional.empty());
        when(buildingMonthKpiRepository
                .findByBuildingIdAndMonth(input.buildingId(), input.month()))
                .thenReturn(Optional.of(existing));

        // when
        var result = noiService.recalculateMonthlyKpi(input);
        // then
        assertThat(result).isSameAs(existing);
        assertThat(result.getComparable()).isFalse();
        assertThat(result.getNoiChange()).isNull();
        assertThat(result.getNoi()).isEqualByComparingTo("9500000");
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(input.buildingId(), input.month().minusMonths(1));
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(input.buildingId(), input.month());
        verify(buildingMonthKpiRepository, never()).save(any());
    }
    // 전월 운영비가 미등록된 경우 재집계 시 NOI를 비교하지 않는다.
    @Test
    void recalculatesAsNotComparableWhenPreviousExpenseIsMissing() {
        var input = monthlyKpiInput();
        var previous = BuildingMonthKpi.builder()
                .buildingId(input.buildingId()).month(input.month().minusMonths(1))
                .noi(BigDecimal.valueOf(7000000))
                .expenseRegistered(false)
                .build();
        var existing = BuildingMonthKpi.builder()
                .id(42L)
                .buildingId(input.buildingId()).month(input.month())
                .noi(BigDecimal.valueOf(8000000))
                .expenseRegistered(true)
                .comparable(true)
                .noiChange(BigDecimal.valueOf(1000000))
                .build();
        when(buildingMonthKpiRepository.findByBuildingIdAndMonth(input.buildingId(), input.month().minusMonths(1)))
                .thenReturn(Optional.of(previous));
        when(buildingMonthKpiRepository.findByBuildingIdAndMonth(input.buildingId(), input.month()))
                .thenReturn(Optional.of(existing));

        // when
        var result = noiService.recalculateMonthlyKpi(input);
        // then
        assertThat(result).isSameAs(existing);
        assertThat(result.getComparable()).isFalse();
        assertThat(result.getNoiChange()).isNull();
        assertThat(result.getExpenseRegistered()).isTrue();
        assertThat(result.getNoi()).isEqualByComparingTo("9500000");
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(input.buildingId(), input.month().minusMonths(1));
        verify(buildingMonthKpiRepository).findByBuildingIdAndMonth(input.buildingId(), input.month());
        verify(buildingMonthKpiRepository, never()).save(any());
    }

    // 활성 건물 두개의 월별 KPI를 각각 집계한다.
    @Test
    void aggregateMonthlyKpisForAllActiveBuildings() {
        // given
        mockTwoActiveBuildings();
        // when
        var result = noiService.aggregateAllMonthlyKpis(targetMonth);
        // then
        assertThat(result).hasSize(2);
        var first = result.getFirst();
        var second = result.getLast();

        assertThat(first.buildingId()).isEqualTo(1L);
        assertThat(first.month()).isEqualTo(monthStart);
        assertThat(first.rentIncome()).isEqualByComparingTo("10000000");
        assertThat(first.mgmtIncome()).isEqualByComparingTo("2000000");
        assertThat(first.operatingExpense()).isEqualByComparingTo("3000000");
        assertThat(first.leasePayment()).isEqualByComparingTo("4000000");
        assertThat(first.totalUnits()).isEqualTo(10);
        assertThat(first.vacantUnits()).isEqualTo(2);
        assertThat(first.expenseRegistered()).isTrue();

        assertThat(second.buildingId()).isEqualTo(2L);
        assertThat(second.month()).isEqualTo(monthStart);
        assertThat(second.rentIncome()).isEqualByComparingTo("20000000");
        assertThat(second.mgmtIncome()).isEqualByComparingTo("3000000");
        assertThat(second.operatingExpense()).isEqualByComparingTo("5000000");
        assertThat(second.leasePayment()).isEqualByComparingTo("7000000");
        assertThat(second.totalUnits()).isEqualTo(20);
        assertThat(second.vacantUnits()).isEqualTo(3);
        assertThat(second.expenseRegistered()).isTrue();

        verify(buildingRepository).findAllActiveBuildingIds();
        verify(monthlyKpiAggregationRepository).findMonthlyIncome(1L, monthStart);
        verify(monthlyKpiAggregationRepository).findMonthlyIncome(2L, monthStart);
    }

    // 건물 한 곳의 집계 쿼리 결과를 가짜 값으로 준비한다.
    private void mockActiveBuildingKpi(Long id, long rent, long managementFee,
                                       long expense, long leasePayment, long units, long vacant, boolean expenseRegistered) {
        var income = mock(MonthlyKpiAggregationRepository.MonthlyIncomeProjection.class);
        when(income.getRentIncome()).thenReturn(BigDecimal.valueOf(rent));
        when(income.getMgmtIncome()).thenReturn(BigDecimal.valueOf(managementFee));
        when(monthlyKpiAggregationRepository.findMonthlyIncome(id, monthStart)).thenReturn(income);
        when(monthlyKpiAggregationRepository.findMonthlyOperatingExpense(id, monthStart))
                .thenReturn(BigDecimal.valueOf(expense));
        when(monthlyKpiAggregationRepository.findMonthlyLeasePayment(id, monthStart))
                .thenReturn(BigDecimal.valueOf(leasePayment));
        when(monthlyKpiAggregationRepository.countTotalUnits(id)).thenReturn(units);
        when(monthlyKpiAggregationRepository.countVacantUnits(id, monthEnd)).thenReturn(vacant);
        when(monthlyKpiAggregationRepository.findFullOccupancyIncome(id)).thenReturn(BigDecimal.valueOf(30_000_000));
        when(monthlyKpiAggregationRepository.findVacancyLoss(id, monthEnd)).thenReturn(BigDecimal.valueOf(2_000_000));
        when(monthlyKpiAggregationRepository.countTargetMissingUnits(id)).thenReturn(0L);
        when(monthlyKpiAggregationRepository.existsMonthlyLeasePayment(id, monthStart)).thenReturn(true);
        when(monthlyKpiAggregationRepository.existsMonthlyOperatingExpense(id, monthStart)).thenReturn(expenseRegistered);
    }

    // 활성 건물이 없으면 빈 리스트를 반환한다.
    @Test
    void returnsEmptyListWhenNoActiveBuildingsExist() {
        when(buildingRepository.findAllActiveBuildingIds()).thenReturn(List.of());
        var result = noiService.aggregateAllMonthlyKpis(targetMonth);
        assertThat(result).isEmpty();
        verify(buildingRepository).findAllActiveBuildingIds();
        verifyNoInteractions(monthlyKpiAggregationRepository);
    }

    // 일부 건물의 운영비가 미등록되어도 전체 건물의 KPI를 집계한다.
    @Test
    void aggregatesAllBuildingsWhenSomeOperatingExpensesAreMissing() {
        when(buildingRepository.findAllActiveBuildingIds()).thenReturn(List.of(1L, 2L));
        mockActiveBuildingKpi(1L, 10_000_000, 2_000_000, 3_000_000, 4_000_000, 10L, 2L, true);
        mockActiveBuildingKpi(2L, 20_000_000, 3_000_000, 0, 7_000_000, 20L, 3L, false);

        var result = noiService.aggregateAllMonthlyKpis(targetMonth);

        assertThat(result).hasSize(2);
        var first = result.getFirst();
        var second = result.getLast();

        assertThat(first.buildingId()).isEqualTo(1L);
        assertThat(first.operatingExpense()).isEqualByComparingTo("3000000");
        assertThat(first.expenseRegistered()).isTrue();
        assertThat(second.buildingId()).isEqualTo(2L);
        assertThat(second.operatingExpense()).isZero();
        assertThat(second.expenseRegistered()).isFalse();
        assertThat(second.rentIncome()).isEqualByComparingTo("20000000");

        verify(buildingRepository).findAllActiveBuildingIds();
        verify(monthlyKpiAggregationRepository).findMonthlyIncome(1L, monthStart);
        verify(monthlyKpiAggregationRepository).findMonthlyIncome(2L, monthStart);
        verify(monthlyKpiAggregationRepository).existsMonthlyOperatingExpense(1L, monthStart);
        verify(monthlyKpiAggregationRepository).existsMonthlyOperatingExpense(2L, monthStart);
    }

    // 활성 건물 두 곳의 집계 결과를 준비하고 전월 KPI는 없는 상태로 둔다.
    private void mockTwoActiveBuildingsForPersistence() {
        mockTwoActiveBuildings();
        for (long id : List.of(1L, 2L)) {
            when(buildingMonthKpiRepository.findByBuildingIdAndMonth(id, monthStart.minusMonths(1)))
                    .thenReturn(Optional.empty());
        }
    }

    // 활성 건물 두 곳과 각 건물의 집계 결과를 준비한다.
    private void mockTwoActiveBuildings() {
        when(buildingRepository.findAllActiveBuildingIds()).thenReturn(List.of(1L, 2L));
        mockActiveBuildingKpi(1L, 10_000_000, 2_000_000, 3_000_000, 4_000_000, 10L, 2L, true);
        mockActiveBuildingKpi(2L, 20_000_000, 3_000_000, 5_000_000, 7_000_000, 20L, 3L, true);

    }

    // 당월 KPI가 이미 저장된 건물을 준비한다.
    private BuildingMonthKpi mockExistingMonthlyKpi(Long id) {
        var existing = BuildingMonthKpi.builder()
                .buildingId(id)
                .month(monthStart)
                .noi(BigDecimal.valueOf(1_000_000))
                .build();
        when(buildingMonthKpiRepository.existsByBuildingIdAndMonth(id, monthStart)).thenReturn(true);
        when(buildingMonthKpiRepository.findByBuildingIdAndMonth(id, monthStart))
                .thenReturn(Optional.of(existing));
        return existing;
    }

    // 두 건물 모두 당월 KPI가 없으면 건물별로 한 건씩 저장한다.
    @Test
    void savesAllMonthlyKpisWhenBothBuildingsAreNew() {
        mockTwoActiveBuildingsForPersistence();
        when(buildingMonthKpiRepository.existsByBuildingIdAndMonth(1L, monthStart)).thenReturn(false);
        when(buildingMonthKpiRepository.existsByBuildingIdAndMonth(2L, monthStart)).thenReturn(false);
        when(buildingMonthKpiRepository.save(any(BuildingMonthKpi.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = noiService.aggregateAndSaveAllMonthlyKpis(targetMonth);

        var saved = ArgumentCaptor.forClass(BuildingMonthKpi.class);
        verify(buildingMonthKpiRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).containsExactlyElementsOf(result);
        assertThat(result).extracting(BuildingMonthKpi::getBuildingId).containsExactly(1L, 2L);
        assertThat(result).extracting(BuildingMonthKpi::getMonth).containsOnly(monthStart);
        assertThat(result.getFirst().getNoi()).isEqualByComparingTo("9000000");
        assertThat(result.getLast().getNoi()).isEqualByComparingTo("18000000");
    }

    // 두 건물 모두 당월 KPI가 있으면 기존 엔티티만 갱신한다.
    @Test
    void recalculatesAllMonthlyKpisWhenBothBuildingsExist() {
        mockTwoActiveBuildingsForPersistence();
        var first = mockExistingMonthlyKpi(1L);
        var second = mockExistingMonthlyKpi(2L);

        var result = noiService.aggregateAndSaveAllMonthlyKpis(targetMonth);

        assertThat(result).containsExactly(first, second);
        assertThat(first.getNoi()).isEqualByComparingTo("9000000");
        assertThat(second.getNoi()).isEqualByComparingTo("18000000");
        verify(buildingMonthKpiRepository, never()).save(any());
    }

    // 당월 KPI가 있는 건물은 재집계하고 없는 건물만 신규 저장한다.
    @Test
    void recalculatesExistingKpiAndSavesOnlyTheNewKpi() {
        mockTwoActiveBuildingsForPersistence();
        var existing = mockExistingMonthlyKpi(1L);
        when(buildingMonthKpiRepository.existsByBuildingIdAndMonth(2L, monthStart)).thenReturn(false);
        when(buildingMonthKpiRepository.save(any(BuildingMonthKpi.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = noiService.aggregateAndSaveAllMonthlyKpis(targetMonth);

        assertThat(result).hasSize(2);
        assertThat(result.getFirst()).isSameAs(existing);
        assertThat(existing.getNoi()).isEqualByComparingTo("9000000");
        var saved = ArgumentCaptor.forClass(BuildingMonthKpi.class);
        verify(buildingMonthKpiRepository).save(saved.capture());
        assertThat(saved.getValue()).isSameAs(result.getLast());
        assertThat(saved.getValue().getBuildingId()).isEqualTo(2L);
        assertThat(saved.getValue().getMonth()).isEqualTo(monthStart);
        assertThat(saved.getValue().getNoi()).isEqualByComparingTo("18000000");
    }

    // 활성 건물이 없으면 집계와 저장을 모두 건너뛴다.
    @Test
    void skipsMonthlyKpiPersistenceWhenNoBuildingsAreActive() {
        when(buildingRepository.findAllActiveBuildingIds()).thenReturn(List.of());

        var result = noiService.aggregateAndSaveAllMonthlyKpis(targetMonth);

        assertThat(result).isEmpty();
        verify(buildingRepository).findAllActiveBuildingIds();
        verifyNoInteractions(monthlyKpiAggregationRepository, buildingMonthKpiRepository);
    }

    // 해당 월의 마감 상태를 원하는 값으로 준비한다.
    private void mockMonthClose(LocalDate month, MonthCloseStatus status) {
        when(monthCloseRepository.findById(month)).thenReturn(Optional.of(monthClose));
        when(monthClose.getStatus()).thenReturn(status);
    }

    // 마감 확정 월은 중복 조회나 신규 저장 전에 차단한다.
    @Test
    void rejectsSavingKpiForLockedMonth() {
        var input = monthlyKpiInput();
        mockMonthClose(input.month(), MonthCloseStatus.LOCKED);

        assertThatThrownBy(() -> noiService.saveMonthlyKpi(input))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_LOCKED));


        verifyNoInteractions(buildingMonthKpiRepository);
    }

    // 마감 확정 월은 기존 KPI를 불러와 변경하기 전에 차단한다.
    @Test
    void rejectsRecalculatingKpiForLockedMonth() {
        var input = monthlyKpiInput();
        mockMonthClose(input.month(), MonthCloseStatus.LOCKED);

        assertThatThrownBy(() -> noiService.recalculateMonthlyKpi(input))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_LOCKED));


        verifyNoInteractions(buildingMonthKpiRepository);
    }

    // 마감 확정 월은 활성 건물 목록 조회와 집계를 시작하지 않는다.
    @Test
    void rejectsSavingAllKpisForLockedMonth() {
        mockMonthClose(monthStart, MonthCloseStatus.LOCKED);

        assertThatThrownBy(() -> noiService.aggregateAndSaveAllMonthlyKpis(targetMonth))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_LOCKED));


        verifyNoInteractions(buildingRepository, monthlyKpiAggregationRepository, buildingMonthKpiRepository);
    }

    // 현재 정책상 마감 전과 검토 중인 월에는 신규 KPI 저장을 허용한다.
    @ParameterizedTest
    @EnumSource(value = MonthCloseStatus.class, names = {"OPEN", "REVIEW"})
    void savesKpiForUnlockedMonth(MonthCloseStatus status) {
        var input = monthlyKpiInput();
        mockMonthClose(input.month(), status);
        when(buildingMonthKpiRepository.existsByBuildingIdAndMonth(input.buildingId(), input.month()))
                .thenReturn(false);
        when(buildingMonthKpiRepository.save(any(BuildingMonthKpi.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = noiService.saveMonthlyKpi(input);

        assertThat(result.getMonth()).isEqualTo(input.month());
        assertThat(result.getNoi()).isEqualByComparingTo("9500000");
        verify(buildingMonthKpiRepository).save(result);
    }

    // 월마감 기록이 아직 없는 월에도 기존 KPI를 재집계할 수 있다.
    @Test
    void recalculatesKpiWhenMonthCloseIsMissing() {
        var input = monthlyKpiInput();
        when(monthCloseRepository.findById(input.month())).thenReturn(Optional.empty());
        var existing = BuildingMonthKpi.builder()
                .buildingId(input.buildingId())
                .month(input.month())
                .noi(BigDecimal.ZERO)
                .build();
        when(buildingMonthKpiRepository.findByBuildingIdAndMonth(input.buildingId(), input.month()))
                .thenReturn(Optional.of(existing));

        var result = noiService.recalculateMonthlyKpi(input);

        assertThat(result).isSameAs(existing);
        assertThat(result.getNoi()).isEqualByComparingTo("9500000");
        verify(monthCloseRepository).findById(input.month());
        verify(buildingMonthKpiRepository, never()).save(any());
    }

    // 활성 건물의 KPI가 모두 계산된 월은 마감을 확정한다.
    @Test
    void confirmsMonthCloseWhenAllActiveBuildingsHaveKpi() {
        var targetMonth = YearMonth.of(2026, 1);
        var month = targetMonth.atDay(1);
        when(monthCloseRepository.findById(month)).thenReturn(Optional.of(monthClose));
        givenLatestBatch(targetMonth, run -> run.succeed(2));
        when(buildingRepository.findAllActiveBuildingIds()).thenReturn(List.of(1L, 2L));
        when(buildingMonthKpiRepository.existsByBuildingIdAndMonth(1L, month)).thenReturn(true);
        when(buildingMonthKpiRepository.existsByBuildingIdAndMonth(2L, month)).thenReturn(true);

        var result = noiService.confirmMonthClose(targetMonth, 10L);

        assertThat(result).isSameAs(monthClose);
        verify(monthClose).confirm(10L);
    }

    // KPI가 계산되지 않은 활성 건물이 있으면 마감을 확정하지 않는다.
    @Test
    void rejectsMonthCloseWhenKpiIsMissing() {
        var targetMonth = YearMonth.of(2026, 1);
        var month = targetMonth.atDay(1);
        when(monthCloseRepository.findById(month)).thenReturn(Optional.of(monthClose));
        givenLatestBatch(targetMonth, run -> run.succeed(2));
        when(buildingRepository.findAllActiveBuildingIds()).thenReturn(List.of(1L, 2L));
        when(buildingMonthKpiRepository.existsByBuildingIdAndMonth(1L, month)).thenReturn(true);
        when(buildingMonthKpiRepository.existsByBuildingIdAndMonth(2L, month)).thenReturn(false);

        assertThatThrownBy(() -> noiService.confirmMonthClose(targetMonth, 10L))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.KPI_NOT_CALCULATED));


        verify(monthClose, never()).confirm(any());
    }

    // 최근 배치가 실패한 월은 확정할 수 없다.
    @Test
    void rejectsMonthCloseWhenLatestBatchFailed() {
        assertConfirmRejectedByBatch(run -> run.fail("집계 실패"));
    }

    // 배치가 아직 실행 중인 월은 확정할 수 없다.
    @Test
    void rejectsMonthCloseWhenBatchIsRunning() {
        assertConfirmRejectedByBatch(run -> { });
    }

    // 배치를 한 번도 실행하지 않은 월은 확정할 수 없다.
    @Test
    void rejectsMonthCloseWhenBatchNeverRan() {
        var targetMonth = YearMonth.of(2026, 1);
        when(monthCloseRepository.findById(targetMonth.atDay(1))).thenReturn(Optional.of(monthClose));

        assertThatThrownBy(() -> noiService.confirmMonthClose(targetMonth, 10L))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_BATCH_NOT_SUCCEEDED));
        verify(monthClose, never()).confirm(any());
    }

    private void assertConfirmRejectedByBatch(Consumer<BatchRun> finish) {
        var targetMonth = YearMonth.of(2026, 1);
        when(monthCloseRepository.findById(targetMonth.atDay(1))).thenReturn(Optional.of(monthClose));
        givenLatestBatch(targetMonth, finish);

        assertThatThrownBy(() -> noiService.confirmMonthClose(targetMonth, 10L))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_BATCH_NOT_SUCCEEDED));
        verify(monthClose, never()).confirm(any());
    }

    // 해당 월의 최근 배치 실행을 원하는 상태로 준비한다.
    private void givenLatestBatch(YearMonth targetMonth, Consumer<BatchRun> finish) {
        var run = BatchRun.start(BatchJobType.MONTH_CLOSE, targetMonth, 1L);
        finish.accept(run);
        when(batchRunRepository.findTopByJobTypeAndTargetMonthOrderByIdDesc(
                BatchJobType.MONTH_CLOSE, targetMonth.atDay(1))).thenReturn(Optional.of(run));
    }

    // 마감 정보가 없는 월은 확정할 수 없다.
    @Test
    void rejectsMonthCloseWhenMonthCloseIsMissing() {
        var targetMonth = YearMonth.of(2026, 1);
        when(monthCloseRepository.findById(targetMonth.atDay(1))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> noiService.confirmMonthClose(targetMonth, 10L))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_NOT_FOUND));


        verifyNoInteractions(buildingRepository, buildingMonthKpiRepository);
    }

    // 마감이 확정된 월의 마감을 취소한다.
    @Test
    void cancelsMonthCloseSuccessfully() {
        var targetMonth = YearMonth.of(2026, 1);
        var month = targetMonth.atDay(1);
        when(monthCloseRepository.findById(month)).thenReturn(Optional.of(monthClose));
        // when
        var result = noiService.cancelMonthClose(targetMonth);

        // then
        assertThat(result).isSameAs(monthClose);
        verify(monthClose).cancel();
        verify(monthCloseRepository).findById(month);
        verify(monthCloseRepository,never()).save(any());
    }

    // 마감 정보가 없는 월은 마감 취소를 할 수 없다.
    @Test
    void rejectsCancelWhenMonthCloseIsMissing() {
        // given
        when(monthCloseRepository.findById(monthStart)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(()->noiService.cancelMonthClose(targetMonth))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_NOT_FOUND));

        verify(monthCloseRepository).findById(monthStart);
        verify(monthClose, never()).cancel();
        verify(monthCloseRepository, never()).save(any());
    }

    // 마감이 확정되지 않은 월을 취소하면 예외를 전달한다.
    @Test
    void rejectsCancelWhenMonthIsNotLocked() {
        // Given
        when(monthCloseRepository.findById(monthStart))
                .thenReturn(Optional.of(monthClose));
        doThrow(new BusinessException(ErrorCode.MONTH_NOT_LOCKED))
                .when(monthClose).cancel();

        // When & Then
        assertThatThrownBy(()->noiService.cancelMonthClose(targetMonth))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_NOT_LOCKED));
        verify(monthCloseRepository).findById(monthStart);
        verify(monthClose).cancel();
        verify(monthCloseRepository, never()).save(any());
    }
    // 월마감 조회
    @Test
    void returnsMonthCloseWhenMonthCloseExists() {
        // Given
        when(monthCloseRepository.findById(monthStart))
                .thenReturn(Optional.of(monthClose));
        //when
        var result = noiService.getMonthClose(targetMonth);

        //then
        assertThat(result).isSameAs(monthClose);
        verify(monthCloseRepository).findById(monthStart);
    }
    // 월마감 정보가 없는 경우 예외 발생
    @Test
    void rejectMonthCloseWhenMonthCloseMissing() {
        // given
        when(monthCloseRepository.findById(targetMonth.atDay(1))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> noiService.getMonthClose(targetMonth))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_NOT_FOUND));


        verifyNoInteractions(buildingRepository, buildingMonthKpiRepository);
    }


}
