package com.premis.domain.noi.service;

/*
 * 1216_김암_임대료, 관리비, 운영비로 NOI를 계산하고 면적을 기준으로 공실률과 점유율을 산출하는 서비스 구현
 * 1217_김암_공실률은 호실 수 기준으로 변경하고 점유율은 면적 기준으로 유지
 *  1229_김암_월마감 배치가 끝난 월의 마감 정보를 만들고 검토 중으로 바꾸는 기능 추가
 */

import com.premis.batch.admin.BatchJobType;
import com.premis.batch.admin.BatchRun;
import com.premis.batch.admin.BatchRunRepository;
import com.premis.batch.admin.BatchRunStatus;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.noi.dto.MonthlyKpiInput;
import com.premis.domain.noi.dto.NoiResponse;
import com.premis.domain.noi.entity.BuildingMonthKpi;
import com.premis.domain.noi.entity.MonthClose;
import com.premis.domain.noi.entity.MonthCloseStatus;
import com.premis.domain.noi.repository.BuildingMonthKpiRepository;
import com.premis.domain.noi.repository.MonthCloseRepository;
import com.premis.domain.noi.repository.MonthlyKpiAggregationRepository;
import org.springframework.transaction.annotation.Transactional;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NoiService {

    // Lombok이 생성자를 만들고 Spring이 그 생성자에 저장소를 주입한다.
    private final BuildingMonthKpiRepository buildingMonthKpiRepository;
    private final MonthlyKpiAggregationRepository monthlyKpiAggregationRepository;
    private final BuildingRepository buildingRepository;
    private final MonthCloseRepository monthCloseRepository;
    private final BatchRunRepository batchRunRepository;

    // 임대료와 관리비를 합한 수입에서 운영비를 차감해 순영업소득(NOI)을 구한다.
    public BigDecimal calculateNoi(BigDecimal rentalIncome, BigDecimal managementFee, BigDecimal operatingExpense) {
        return rentalIncome.add(managementFee).subtract(operatingExpense);
    }

    // 점유율 계산에서 0으로 나누거나 결과가 0~100% 범위를 벗어나는 입력을 막는다.
    private void validateArea(BigDecimal totalArea, BigDecimal occupiedArea) {

        if (totalArea.compareTo(BigDecimal.ZERO) <= 0 || occupiedArea.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("총면적은 0보다 크고 점유면적은 0 이상이어야 합니다.");
        }

        if (occupiedArea.compareTo(totalArea) > 0) {
            throw new IllegalArgumentException("점유면적은 총면적을 초과할 수 없습니다.");
        }
    }

    // 공실률은 전체 호실 중 빈 호실의 비율이다. 백분율로 환산한 뒤 소수 둘째 자리까지 반올림한다.
    public BigDecimal calculateVacancyRate(int totalUnits, int vacantUnits) {
        if (totalUnits <= 0) {
            throw new IllegalArgumentException("전체 호실 수는 0보다 커야 합니다.");
        }
        if (vacantUnits < 0 || vacantUnits > totalUnits) {
            throw new IllegalArgumentException("공실 수는 0 이상 전체 호실 수 이하여야 합니다.");
        }

        return BigDecimal.valueOf(vacantUnits)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(totalUnits), 2, RoundingMode.HALF_UP);
    }

    // 손익분기 입주율은 임대인 지급액과 운영비를 충당하는 데 필요한 수입이 만실 수입에서 차지하는 비율이다.
    // 지급액이나 만실 수입을 알 수 없으면 null을 반환하고, 만실이어도 적자인 건물은 100%를 넘을 수 있다.
    public BigDecimal calculateBreakevenOccupancy(BigDecimal leasePayment, BigDecimal operatingExpense, BigDecimal fullOccupancyIncome) {
        if (leasePayment == null) {
            return null;
        }
        if (fullOccupancyIncome.compareTo(BigDecimal.ZERO)<=0){
            return null;
        }
        return leasePayment
                .add(operatingExpense)
                .multiply(BigDecimal.valueOf(100))
                .divide(fullOccupancyIncome, 2, RoundingMode.HALF_UP);

    }

    // 누적 공실 손실은 공실 시작일부터 기준일까지 비어 있어서 받지 못한 목표 임대료다. 두 날짜를 모두 포함한다.
    // 달마다 비어 있던 일수를 그 달의 실제 일수로 나눠 원 미만은 버린 뒤 더한다. (월 청구·임대인 지급액과 같은 기준)
    public BigDecimal calculateCumulativeVacancyLoss(
            BigDecimal targetRent, LocalDate vacantSince, LocalDate baseDate
    ) {
        if (vacantSince == null) { // 임대 중이면 공실 시작일이 없다.
            return null;
        }

        var total = BigDecimal.ZERO;
        var month = YearMonth.from(vacantSince);
        var lastMonth = YearMonth.from(baseDate);

        while (!month.isAfter(lastMonth)) {
            // 이 달에서 비어 있던 첫날과 마지막 날을 찾는다.
            var from = vacantSince.isAfter(month.atDay(1)) ? vacantSince : month.atDay(1);
            var to = baseDate.isBefore(month.atEndOfMonth()) ? baseDate : month.atEndOfMonth();
            var days = ChronoUnit.DAYS.between(from, to) + 1; // between은 마지막 날을 세지 않으므로 1을 더한다.

            // 이 달의 손실을 구해 합계에 더한다.
            var monthlyLoss = BigDecimal.valueOf(days)
                    .multiply(targetRent)
                    .divide(BigDecimal.valueOf(month.lengthOfMonth()), 0, RoundingMode.DOWN);
            total = total.add(monthlyLoss);
            month = month.plusMonths(1);
        }
        return total;
    }

    // 점유율은 면적 기준이므로 호실 수로 계산한 공실률과 더해도 100%가 아닐 수 있다.
    public BigDecimal calculateOccupancyRate(BigDecimal totalArea, BigDecimal occupiedArea) {
        validateArea(totalArea, occupiedArea);
        return occupiedArea.multiply(BigDecimal.valueOf(100)).divide(totalArea, 2, RoundingMode.HALF_UP);
    }

    // 당월 NOI에서 전월 NOI를 뺀다. 양수는 증가, 음수는 감소를 뜻한다.
    public BigDecimal calculateNoiChange(BigDecimal currentNoi, BigDecimal previousNoi) {
        return currentNoi.subtract(previousNoi);
    }

    // 두 달 모두 운영비 등록이 확인돼야 비교할 수 있다. 등록한 금액이 0원이어도 비교 가능하다.
    public boolean isComparable(BuildingMonthKpi current, BuildingMonthKpi previous) {
        return current != null && previous != null && Boolean.TRUE.equals(current.getExpenseRegistered()) && Boolean.TRUE.equals(previous.getExpenseRegistered());
    }

    // 건물과 월로 KPI 한 건을 찾는다. 해당 월의 자료가 필수인 조회에서 사용한다.
    @Transactional(readOnly = true)
    public BuildingMonthKpi getBuildingMonthKpi(Long buildingId, LocalDate month) {
        return buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, month)
                .orElseThrow(() -> new IllegalArgumentException("해당월의 KPI가 없습니다."));
    }

    // 시작월과 종료월을 포함해 월순으로 조회한다. 두 월이 같으면 한 달만 조회하고 자료가 없으면 빈 목록을 반환한다.
    @Transactional(readOnly = true)
    public List<BuildingMonthKpi> getBuildingMonthKpis(Long buildingId, LocalDate startMonth, LocalDate endMonth) {
        if (startMonth.isAfter(endMonth)) {
            throw new BusinessException(ErrorCode.INVALID_MONTH_RANGE);
        }
        return buildingMonthKpiRepository.findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(buildingId, startMonth, endMonth);
    }

    // 조회한 두 달의 NOI로 증감액을 직접 계산한다.
    @Transactional(readOnly = true)
    public Optional<BigDecimal> getNoiChange(Long buildingId, LocalDate month) {
        // 당월은 조회 대상이므로 자료가 없으면 여기서 예외가 발생한다.
        var currentMonthKpi = getBuildingMonthKpi(buildingId, month);

        // 최초 집계 월에는 전월 자료가 없을 수 있어 저장소에서 직접 조회한다.
        var previousMonthKpi = buildingMonthKpiRepository.findByBuildingIdAndMonth(buildingId, month.minusMonths(1)).orElse(null);

        // 비교할 수 없는 경우는 빈 Optional로, 두 달의 NOI가 같은 경우는 0원으로 구분한다.
        if (!isComparable(currentMonthKpi, previousMonthKpi)) {
            return Optional.empty();
        }

        return Optional.of(calculateNoiChange(currentMonthKpi.getNoi(), previousMonthKpi.getNoi()));
    }

    // 공실률은 여기서 계산하고, 증감액과 비교 가능 여부는 DTO 변환 시 KPI에 저장된 값을 사용한다.
    @Transactional(readOnly = true)
    public NoiResponse getNoiResponse(Long buildingId, LocalDate month) {
        return toNoiResponse(getBuildingMonthKpi(buildingId, month));
    }

    // 저장된 KPI에 공실률을 계산해 더한 응답 DTO로 변환한다.
    private NoiResponse toNoiResponse(BuildingMonthKpi kpi) {
        var vacancyRate = calculateVacancyRate(kpi.getTotalUnits(), kpi.getVacantUnits());
        return NoiResponse.from(kpi, vacancyRate);
    }


    // 기간 내 월별 KPI를 조회한다. 건물 ID가 없으면 전체 건물을 조회한다.
    @Transactional(readOnly = true)
    public List<NoiResponse> getKpis(Long buildingId, YearMonth fromMonth, YearMonth toMonth) {
        var startMonth = fromMonth.atDay(1);
        var endMonth = toMonth.atDay(1);
        List<BuildingMonthKpi> kpis;

        if (startMonth.isAfter(endMonth)) {
            throw new BusinessException(ErrorCode.INVALID_MONTH_RANGE);
        }

        if (buildingId == null) {
            kpis = buildingMonthKpiRepository.findAllByMonthBetweenOrderByMonthAsc(startMonth, endMonth);
        } else {
            kpis = buildingMonthKpiRepository.findAllByBuildingIdAndMonthBetweenOrderByMonthAsc(buildingId, startMonth, endMonth);
        }
        return kpis.stream().map(this::toNoiResponse).toList();
    }

    // 집계 입력값으로 저장 전의 KPI를 만든다. NOI에는 기타수입을 더하고 전월 비교 정보는 저장할 때 채운다.
    public BuildingMonthKpi createMonthlyKpi(MonthlyKpiInput input) {
        var noi = calculateNoi(
                input.rentIncome(),
                input.mgmtIncome(),
                input.operatingExpense()
                );
        return BuildingMonthKpi.builder()
                .buildingId(input.buildingId())
                .month(input.month())
                .rentIncome(input.rentIncome())
                .mgmtIncome(input.mgmtIncome())
                .otherIncome(input.otherIncome())
                .operatingExpense(input.operatingExpense())
                .noi(noi.add(input.otherIncome()))
                .totalUnits(input.totalUnits())
                .vacantUnits(input.vacantUnits())
                .expenseRegistered(input.expenseRegistered())
                .leasePayment(input.leasePayment())
                .masterLeaseRegistered(input.masterLeaseRegistered())
                .fullOccupancyIncome(input.fullOccupancyIncome())
                .vacancyLoss(input.vacancyLoss())
                .targetMissingUnits(input.targetMissingUnits())
                .breakevenOccupancy(breakevenOccupancyOf(input))
                .comparable(false)
                .noiChange(null).build();
    }

    // 운영비나 임대인 지급액이 등록되지 않은 달은 손익분기 입주율을 계산하지 않는다.
    private BigDecimal breakevenOccupancyOf(MonthlyKpiInput input) {
        if (input.expenseRegistered() == false || input.masterLeaseRegistered() == false) {
            return null;
        }
        return calculateBreakevenOccupancy(
                input.leasePayment(),
                input.operatingExpense(),
                input.fullOccupancyIncome()
        );
    }

    // 월별 KPI를 신규 저장한다. 마감된 월이거나 이미 저장된 건물·월이면 예외가 발생한다.
    @Transactional
    public BuildingMonthKpi saveMonthlyKpi(MonthlyKpiInput input) {
        // 저장전에 중복데이터 존재 여부 확인 검증
        validateMonthNotLocked(input.month());
        if (buildingMonthKpiRepository.existsByBuildingIdAndMonth(input.buildingId(), input.month())) {
            throw new IllegalArgumentException("이미 입력한 데이터입니다.");
        }

        var kpi = createMonthlyKpi(input);

        // 신규 저장 전에 전월 대비 NOI 증감액을 반영한다.
        updateNoiChange(kpi);

        return buildingMonthKpiRepository.save(kpi);
    }

    // 저장된 월별 KPI를 새 입력값으로 다시 계산한다. 변경 내용은 트랜잭션 종료 시 변경 감지로 저장된다.
    @Transactional
    public BuildingMonthKpi recalculateMonthlyKpi(MonthlyKpiInput input) {
        var buildingId = input.buildingId();
        var month = input.month();

        // 그월이 마감인지 미리 검증
        validateMonthNotLocked(month);

        var kpi = getBuildingMonthKpi(buildingId, month);

        var recalculateNoi = calculateNoi(input.rentIncome(), input.mgmtIncome(), input.operatingExpense()).add(input.otherIncome());
        kpi.updateMonthlyKpi(input, recalculateNoi, breakevenOccupancyOf(input));
        // 재집계로 초기화된 전월 비교정보를 변경된 NOI 기준으로 다시 계산한다.
        updateNoiChange(kpi);


        return kpi;
    }

    // 건물 한 곳의 월별 수입, 운영비, 임대인 지급액과 호실 현황을 집계한다. 공실은 월말일 기준으로 센다.
    public MonthlyKpiInput aggregateMonthlyKpi(
            Long buildingId,
            YearMonth targetMonth
    ) {
        var monthStart = targetMonth.atDay(1);
        var monthEnd = targetMonth.atEndOfMonth();
        var income = monthlyKpiAggregationRepository.findMonthlyIncome(buildingId, monthStart);
        var operatingExpense = monthlyKpiAggregationRepository.findMonthlyOperatingExpense(buildingId, monthStart);
        var leasePayment = monthlyKpiAggregationRepository.findMonthlyLeasePayment(buildingId, monthStart);
        var totalUnits = monthlyKpiAggregationRepository.countTotalUnits(buildingId);
        var vacantUnits = monthlyKpiAggregationRepository.countVacantUnits(buildingId, monthEnd);
        var expenseRegistered = monthlyKpiAggregationRepository.existsMonthlyOperatingExpense(buildingId, monthStart);
        var masterLeaseRegistered = monthlyKpiAggregationRepository.existsMonthlyLeasePayment(buildingId, monthStart);
        var fullOccupancyIncome = monthlyKpiAggregationRepository.findFullOccupancyIncome(buildingId);
        var vacancyLoss = monthlyKpiAggregationRepository.findVacancyLoss(buildingId, monthEnd);
        var targetMissingUnits = monthlyKpiAggregationRepository.countTargetMissingUnits(buildingId);
        return new MonthlyKpiInput(
                buildingId,
                monthStart,
                income.getRentIncome(),
                income.getMgmtIncome(),
                BigDecimal.ZERO,
                operatingExpense,
                Math.toIntExact(totalUnits),
                Math.toIntExact(vacantUnits),
                expenseRegistered,
                leasePayment,
                masterLeaseRegistered,
                fullOccupancyIncome,
                vacancyLoss,
                Math.toIntExact(targetMissingUnits)
        );
    }

    // 건물 한 곳의 월별 KPI를 집계해 신규 저장한다.
    @Transactional
    public BuildingMonthKpi aggregateAndSaveMonthlyKpi(
            Long buildingId,
            YearMonth targetMonth
    ) {
        var input = aggregateMonthlyKpi(buildingId, targetMonth);
        return saveMonthlyKpi(input);
    }

    // 건물 한 곳의 월별 KPI를 다시 집계해 저장된 값을 갱신한다.
    @Transactional
    public BuildingMonthKpi aggregateAndRecalculateMonthlyKpi(
            Long buildingId,
            YearMonth targetMonth
    ) {
        var aggregateMonthlyKpi = aggregateMonthlyKpi(buildingId, targetMonth);
        return recalculateMonthlyKpi(aggregateMonthlyKpi);
    }

    // 전월 KPI를 조회하여 비교 가능 여부와 NOI 증감액을 계산하고 당월 KPI에 반영한다.
    private void updateNoiChange(BuildingMonthKpi currentKpi) {


        // 최초 집계 월에는 전월 자료가 없을 수 있어 저장소에서 직접 조회한다.
        var previousMonthKpi = buildingMonthKpiRepository.findByBuildingIdAndMonth(currentKpi.getBuildingId(), currentKpi.getMonth().minusMonths(1)).orElse(null);

        // 비교 가능 여부
        var comparable = isComparable(currentKpi, previousMonthKpi);
        // 비교할 수 없는 경우는 null로, 두 달의 NOI가 같은 경우는 0원으로 구분한다.

        var noiChange = comparable ?
                calculateNoiChange(currentKpi.getNoi(), previousMonthKpi.getNoi())
                : null;
        currentKpi.updateNoiChange(comparable, noiChange);
    }

    // 활성 건물 전체의 월별 KPI를 집계한다.
    @Transactional(readOnly = true)
    public List<MonthlyKpiInput> aggregateAllMonthlyKpis(YearMonth targetMonth) {
        var buildingIds = buildingRepository.findAllActiveBuildingIds();
        return buildingIds.stream()
                .map(buildingId -> aggregateMonthlyKpi(buildingId, targetMonth))
                .toList();
    }

    // 활성 건물전체의 월별 KPI를 집계하고 신규저장하거나 재집계한다.
    @Transactional
    public List<BuildingMonthKpi> aggregateAndSaveAllMonthlyKpis(YearMonth targetMonth) {
        // 마감인지 미리 검증
        validateMonthNotLocked(targetMonth.atDay(1));

        var inputs = aggregateAllMonthlyKpis(targetMonth);
        return inputs.stream()
                .map(this::saveOrRecalculateMonthlyKpi)
                .toList();
    }

    // 해당 건물·월의 KPI가 있으면 재계산하고 없으면 신규 저장한다.
    private BuildingMonthKpi saveOrRecalculateMonthlyKpi(
            MonthlyKpiInput input
    ) {

        return buildingMonthKpiRepository.existsByBuildingIdAndMonth(input.buildingId(), input.month()) ?
                recalculateMonthlyKpi(input) :
                saveMonthlyKpi(input);
    }

    // 마감이 확정된 월은 KPI 저장 및 재집계를 차단한다.
    private void validateMonthNotLocked(LocalDate month) {
        var monthClose = monthCloseRepository.findById(month)
                .orElse(null);

        if (monthClose != null && monthClose.getStatus() == MonthCloseStatus.LOCKED) {
            throw new BusinessException(ErrorCode.MONTH_CLOSE_LOCKED);
        }
    }

    //집계를 시작하기 전에 해당월의 마감 정보가 없으면 만든다.
    @Transactional
    public void prepareMonthClose(YearMonth targetMonth) {
        var month = targetMonth.atDay(1);
        if (!monthCloseRepository.existsById(month)) {
            monthCloseRepository.save(MonthClose.create(month));
        }
    }

    // 집계가 끝난 월을 검토 중으로 바꾼다.
    @Transactional
    public MonthClose reviewMonthClose(YearMonth targetMonth, Long batchRunId) {
        var month = targetMonth.atDay(1);
        var monthClose = monthCloseRepository.findById(month)
                .orElseThrow(() -> new BusinessException(ErrorCode.MONTH_CLOSE_NOT_FOUND));
        monthClose.review(batchRunId);
        return monthClose;
    }

    // 가장 최근 월마감 배치가 성공한 월만 확정할 수 있다.

    private void validateLatestBatchSucceeded(LocalDate month) {
        var success = batchRunRepository
                .findTopByJobTypeAndTargetMonthOrderByIdDesc(BatchJobType.MONTH_CLOSE, month)
                .filter(run-> run.getStatus()== BatchRunStatus.SUCCESS)
                .isPresent();
        if (!success) {
            throw new BusinessException(ErrorCode.MONTH_CLOSE_BATCH_NOT_SUCCEEDED);
        }

    }
    // 해당 월의 마감을 확정한다.
    @Transactional
    public MonthClose confirmMonthClose(
            YearMonth targetMonth,
            Long userId
    ) {
        var month = targetMonth.atDay(1);
        var monthClose = monthCloseRepository.findById(month)
                .orElseThrow(() -> new BusinessException(ErrorCode.MONTH_CLOSE_NOT_FOUND));
        validateLatestBatchSucceeded(month);
        // 활성 건물 중 해당 월 KPI가 계산되지 않은 건물이 있으면 마감할 수 없다.
        var notCalculatedBuildingIds = buildingRepository.findAllActiveBuildingIds().stream()
                .filter(buildingId -> !buildingMonthKpiRepository.existsByBuildingIdAndMonth(buildingId, month))
                .toList();

        if (!notCalculatedBuildingIds.isEmpty()) {
            log.warn("월마감 확정 실패: KPI 미계산 month={}, buildingIds={}", month, notCalculatedBuildingIds);
            throw new BusinessException(ErrorCode.KPI_NOT_CALCULATED);
        }

        // 상태 변경은 엔티티가 처리하고, 트랜잭션 종료 시 변경 감지로 저장된다.
        monthClose.confirm(userId);
        return monthClose;

    }

    // 해당 월의 마감 확정을 취소한다.
    @Transactional
    public MonthClose cancelMonthClose(YearMonth targetMonth) {
        var month = targetMonth.atDay(1);
        var monthClose = monthCloseRepository.findById(month)
                .orElseThrow(() -> new BusinessException(ErrorCode.MONTH_CLOSE_NOT_FOUND));

        // TODO: 월간 보고서(F-38) 구현 후 승인 대기 또는 확정 상태인 경우 마감 취소 차단

        monthClose.cancel();
        return monthClose;
    }

    // 해당 월의 마감 정보를 조회한다. 자료가 없으면 예외가 발생한다.
    @Transactional(readOnly = true)
    public MonthClose getMonthClose(YearMonth targetMonth) {
        var month = targetMonth.atDay(1);
        return monthCloseRepository.findById(month)
                .orElseThrow(() -> new BusinessException(ErrorCode.MONTH_CLOSE_NOT_FOUND));
    }
}
