package com.premis.domain.noi.entity;

import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;

class MonthCloseTest {

    // 마감을 확정하면 상태가 LOCKED로 바뀌고 확정자와 확정일시가 기록된다.
    @Test
    void confirmLocksMonthAndRecordsCloser() {
        var monthClose = new MonthClose();

        monthClose.confirm(10L);

        assertThat(monthClose.getStatus()).isEqualTo(MonthCloseStatus.LOCKED);
        assertThat(monthClose.getClosedBy()).isEqualTo(10L);
        assertThat(monthClose.getClosedAt()).isNotNull();
    }

    // 이미 마감된 월은 다시 확정할 수 없다.
    @Test
    void rejectsConfirmingLockedMonth() {
        var monthClose = new MonthClose();
        monthClose.confirm(10L);

        assertThatThrownBy(() -> monthClose.confirm(20L))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_ALREADY_LOCKED));
        assertThat(monthClose.getClosedBy()).isEqualTo(10L);
    }

    // 확정된 월마감을 취소하면 상태가 OPEN으로 돌아가고 확정자와 확정일시가 지워진다.
    @Test
    void cancelUnlocksMonthAndClearsCloser() {
        var monthClose = new MonthClose();
        monthClose.confirm(10L);
        monthClose.cancel();

        assertThat(monthClose.getStatus()).isEqualTo(MonthCloseStatus.REVIEW);
        assertThat(monthClose.getClosedBy()).isNull();
        assertThat(monthClose.getClosedAt()).isNull();
    }

    // 확정되지 않은 월은 취소할 수 없다.
    @Test
    void rejectsCancelingUnlockedMonth(){
        var monthClose = new MonthClose();

        assertThatThrownBy(() -> monthClose.cancel())
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_NOT_LOCKED));
        assertThat(monthClose.getClosedBy()).isNull();
    }

    // 취소한 월은 다시 확정할 수 있다.
    @Test
    void confirmsAgainAfterCancel() {
        var monthClose = new MonthClose();
        monthClose.confirm(10L);
        monthClose.cancel();
        monthClose.confirm(10L);

        assertThat(monthClose.getStatus()).isEqualTo(MonthCloseStatus.LOCKED);
        assertThat(monthClose.getClosedBy()).isEqualTo(10L);
        assertThat(monthClose.getClosedAt()).isNotNull();
    }

    // 집계가 끝나면 검토 중으로 바뀌고 배치 실행이 연결된다.
    @Test
    void reviewLinksBatchRun() {
        var monthClose = MonthClose.create(LocalDate.of(2026, 12, 1));

        monthClose.review(7L);

        assertThat(monthClose.getMonth()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(monthClose.getStatus()).isEqualTo(MonthCloseStatus.REVIEW);
        assertThat(monthClose.getBatchRunId()).isEqualTo(7L);
    }

    // 확정된 월은 다시 검토 중으로 바꿀 수 없다.
    @Test
    void rejectsReviewingLockedMonth() {
        var monthClose = MonthClose.create(LocalDate.of(2026, 12, 1));
        monthClose.confirm(10L);

        assertThatThrownBy(() -> monthClose.review(7L))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MONTH_CLOSE_LOCKED));
        assertThat(monthClose.getStatus()).isEqualTo(MonthCloseStatus.LOCKED);
    }
}
