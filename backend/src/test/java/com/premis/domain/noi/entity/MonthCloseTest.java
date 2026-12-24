package com.premis.domain.noi.entity;

import org.junit.jupiter.api.Test;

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
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("이미 마감되어 있습니다.");
        assertThat(monthClose.getClosedBy()).isEqualTo(10L);
    }

    // 확정된 월마감을 취소하면 상태가 OPEN으로 돌아가고 확정자와 확정일시가 지워진다.
    @Test
    void cancelUnlocksMonthAndClearsCloser() {
        var monthClose = new MonthClose();
        monthClose.confirm(10L);
        monthClose.cancel();

        assertThat(monthClose.getStatus()).isEqualTo(MonthCloseStatus.OPEN);
        assertThat(monthClose.getClosedBy()).isNull();
        assertThat(monthClose.getClosedAt()).isNull();
    }

    // 확정되지 않은 월은 취소할 수 없다.
    @Test
    void rejectsCancelingUnlockedMonth(){
        var monthClose = new MonthClose();

        assertThatThrownBy(() -> monthClose.cancel())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("마감이 확정되지 않은 월은 취소할 수 없습니다.");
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

}
