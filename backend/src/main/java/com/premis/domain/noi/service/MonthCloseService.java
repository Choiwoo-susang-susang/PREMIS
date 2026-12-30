package com.premis.domain.noi.service;

/*
 1229_김암_NoiService에서 월마감 생성·검토·확정·취소·조회를 분리한 서비스 구현
 */

import com.premis.batch.admin.BatchJobType;
import com.premis.batch.admin.BatchRunRepository;
import com.premis.batch.admin.BatchRunStatus;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.noi.entity.MonthClose;
import com.premis.domain.noi.entity.MonthCloseStatus;
import com.premis.domain.noi.repository.BuildingMonthKpiRepository;
import com.premis.domain.noi.repository.MonthCloseRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;

@Slf4j
@Service
@RequiredArgsConstructor
public class MonthCloseService {

    private final BuildingRepository buildingRepository;
    private final BuildingMonthKpiRepository buildingMonthKpiRepository;
    private final MonthCloseRepository monthCloseRepository;
    private final BatchRunRepository batchRunRepository;

    //확정된 월이거나 월마감 배치가 실행 중이면 재계산할 수 없다.
    @Transactional(readOnly = true)
    public void validateRecalculable(YearMonth targetMonth) {
        var month = targetMonth.atDay(1);

        var monthClose = monthCloseRepository.findById(month).orElse(null);
        if (monthClose != null && monthClose.getStatus() == MonthCloseStatus.LOCKED){
            throw new BusinessException(ErrorCode.MONTH_CLOSE_LOCKED);
        }

        if (batchRunRepository.existsByJobTypeAndStatus(BatchJobType.MONTH_CLOSE, BatchRunStatus.RUNNING)){
            throw new BusinessException(ErrorCode.BATCH_ALREADY_RUNNING);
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
