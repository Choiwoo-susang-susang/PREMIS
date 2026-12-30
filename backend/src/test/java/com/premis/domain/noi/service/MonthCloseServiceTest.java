package com.premis.domain.noi.service;

/*
 1229_김암_월마감 생성·검토·확정·취소·조회를 검증하는 테스트를 NoiServiceTest에서 분리하고 생성·검토 검증 추가
 1230_김암_재계산할 수 없는 월을 거절하는지 검증 추가
 */

import com.premis.batch.admin.BatchJobType;
import com.premis.batch.admin.BatchRun;
import com.premis.batch.admin.BatchRunRepository;
import com.premis.batch.admin.BatchRunStatus;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.noi.entity.MonthClose;
import com.premis.domain.noi.entity.MonthCloseStatus;
import com.premis.domain.noi.repository.BuildingMonthKpiRepository;
import com.premis.domain.noi.repository.MonthCloseRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MonthCloseServiceTest {

    private final YearMonth targetMonth = YearMonth.of(2026, 1);
    private final LocalDate monthStart = targetMonth.atDay(1);

    @Mock
    private BuildingRepository buildingRepository;

    @Mock
    private BuildingMonthKpiRepository buildingMonthKpiRepository;

    @Mock
    private MonthCloseRepository monthCloseRepository;

    @Mock
    private BatchRunRepository batchRunRepository;

    @Mock
    private MonthClose monthClose;

    @InjectMocks
    private MonthCloseService monthCloseService;

    // 마감 정보가 없는 월은 마감 전 상태로 새로 저장한다.
    @Test
    void createsMonthCloseWhenMissing() {
        when(monthCloseRepository.existsById(monthStart)).thenReturn(false);

        monthCloseService.prepareMonthClose(targetMonth);

        var saved = ArgumentCaptor.forClass(MonthClose.class);
        verify(monthCloseRepository).save(saved.capture());
        assertThat(saved.getValue().getMonth()).isEqualTo(monthStart);
        assertThat(saved.getValue().getStatus()).isEqualTo(MonthCloseStatus.OPEN);
    }

    // 마감 정보가 이미 있는 월은 새로 만들지 않는다.
    @Test
    void keepsExistingMonthClose() {
        when(monthCloseRepository.existsById(monthStart)).thenReturn(true);

        monthCloseService.prepareMonthClose(targetMonth);

        verify(monthCloseRepository, never()).save(any());
    }

    // 마감 정보가 없는 월은 처음 집계하는 월이므로 재계산할 수 있다.
    @Test
    void allowsRecalculateWhenMonthCloseIsMissing() {
        when(monthCloseRepository.findById(monthStart)).thenReturn(Optional.empty());

        assertThatCode(() -> monthCloseService.validateRecalculable(targetMonth))
                .doesNotThrowAnyException();
    }

    // 아직 확정하지 않은 월은 재계산할 수 있다.
    @Test
    void allowsRecalculateWhenMonthIsNotLocked() {
        when(monthCloseRepository.findById(monthStart)).thenReturn(Optional.of(monthClose));
        when(monthClose.getStatus()).thenReturn(MonthCloseStatus.REVIEW);

        assertThatCode(() -> monthCloseService.validateRecalculable(targetMonth))
                .doesNotThrowAnyException();
    }

    // 확정된 월은 재계산할 수 없다.
    @Test
    void rejectsRecalculateWhenMonthIsLocked() {
        when(monthCloseRepository.findById(monthStart)).thenReturn(Optional.of(monthClose));
        when(monthClose.getStatus()).thenReturn(MonthCloseStatus.LOCKED);

        assertThatThrownBy(() -> monthCloseService.validateRecalculable(targetMonth))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_LOCKED));
    }

    // 월마감 배치가 이미 실행 중이면 재계산할 수 없다.
    @Test
    void rejectsRecalculateWhenBatchIsRunning() {
        when(batchRunRepository.existsByJobTypeAndStatus(BatchJobType.MONTH_CLOSE, BatchRunStatus.RUNNING))
                .thenReturn(true);

        assertThatThrownBy(() -> monthCloseService.validateRecalculable(targetMonth))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.BATCH_ALREADY_RUNNING));
    }

    // 집계가 끝난 월을 검토 중으로 바꾸고 배치 실행을 연결한다.
    @Test
    void reviewsMonthClose() {
        when(monthCloseRepository.findById(monthStart)).thenReturn(Optional.of(monthClose));

        var result = monthCloseService.reviewMonthClose(targetMonth, 7L);

        assertThat(result).isSameAs(monthClose);
        verify(monthClose).review(7L);
    }

    // 마감 정보가 없는 월은 검토 중으로 바꿀 수 없다.
    @Test
    void rejectsReviewWhenMonthCloseIsMissing() {
        when(monthCloseRepository.findById(monthStart)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> monthCloseService.reviewMonthClose(targetMonth, 7L))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_NOT_FOUND));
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

        var result = monthCloseService.confirmMonthClose(targetMonth, 10L);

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

        assertThatThrownBy(() -> monthCloseService.confirmMonthClose(targetMonth, 10L))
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

        assertThatThrownBy(() -> monthCloseService.confirmMonthClose(targetMonth, 10L))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_BATCH_NOT_SUCCEEDED));
        verify(monthClose, never()).confirm(any());
    }

    private void assertConfirmRejectedByBatch(Consumer<BatchRun> finish) {
        var targetMonth = YearMonth.of(2026, 1);
        when(monthCloseRepository.findById(targetMonth.atDay(1))).thenReturn(Optional.of(monthClose));
        givenLatestBatch(targetMonth, finish);

        assertThatThrownBy(() -> monthCloseService.confirmMonthClose(targetMonth, 10L))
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

        assertThatThrownBy(() -> monthCloseService.confirmMonthClose(targetMonth, 10L))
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
        var result = monthCloseService.cancelMonthClose(targetMonth);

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
        assertThatThrownBy(()->monthCloseService.cancelMonthClose(targetMonth))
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
        assertThatThrownBy(()->monthCloseService.cancelMonthClose(targetMonth))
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
        var result = monthCloseService.getMonthClose(targetMonth);

        //then
        assertThat(result).isSameAs(monthClose);
        verify(monthCloseRepository).findById(monthStart);
    }
    // 월마감 정보가 없는 경우 예외 발생
    @Test
    void rejectMonthCloseWhenMonthCloseMissing() {
        // given
        when(monthCloseRepository.findById(targetMonth.atDay(1))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> monthCloseService.getMonthClose(targetMonth))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_NOT_FOUND));

        verifyNoInteractions(buildingRepository, buildingMonthKpiRepository);
    }
}
