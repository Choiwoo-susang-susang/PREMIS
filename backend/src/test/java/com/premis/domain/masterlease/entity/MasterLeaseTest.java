package com.premis.domain.masterlease.entity;

/*
 * 1227_백종민_마스터리스 기간을 줄일 때 렌트프리도 맞게 줄어드는지 확인하는 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.premis.domain.building.entity.Building;

class MasterLeaseTest {

    private static final LocalDate START = LocalDate.of(2026, 1, 1);
    private static final LocalDate END = LocalDate.of(2028, 12, 31);
    private static final LocalDate NEXT_START = LocalDate.of(2027, 1, 1);
    private static final LocalDate CUT_END = LocalDate.of(2026, 12, 31);

    // 새 시작일 전날로 끝나고, 그 안에 있는 렌트프리는 그대로다
    @Test
    void endBefore_keepsRentFree_whenInsidePeriod() {
        assertRentFree(leaseEndedEarly(START, START.plusMonths(2)), START, START.plusMonths(2));
    }

    // 렌트프리가 줄어든 종료일을 넘으면 종료일까지만 남긴다
    @Test
    void endBefore_cutsRentFree_whenOverEnd() {
        assertRentFree(leaseEndedEarly(LocalDate.of(2026, 11, 1), LocalDate.of(2027, 2, 28)),
                LocalDate.of(2026, 11, 1), CUT_END);
    }

    // 렌트프리가 줄어든 기간 뒤에 있으면 지운다
    @Test
    void endBefore_clearsRentFree_whenAfterEnd() {
        assertRentFree(leaseEndedEarly(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 4, 30)), null, null);
    }

    private MasterLease leaseEndedEarly(LocalDate freeStart, LocalDate freeEnd) {
        MasterLease lease = new MasterLease(new Building(null, "강남빌딩", null, null), START, END,
                BigDecimal.valueOf(10_000_000), BigDecimal.ZERO, freeStart, freeEnd, 2L);
        lease.endBefore(NEXT_START);
        return lease;
    }

    private void assertRentFree(MasterLease lease, LocalDate freeStart, LocalDate freeEnd) {
        assertThat(lease.getEndDate()).isEqualTo(CUT_END);
        assertThat(lease.getRentFreeStart()).isEqualTo(freeStart);
        assertThat(lease.getRentFreeEnd()).isEqualTo(freeEnd);
    }
}
