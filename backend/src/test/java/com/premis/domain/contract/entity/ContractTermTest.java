package com.premis.domain.contract.entity;

/*
 * 1223_백종민_계약 조건을 만들고 줄이고 고치는 규칙 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class ContractTermTest {

    private static final LocalDate START = LocalDate.of(2026, 1, 1);
    private static final LocalDate END = LocalDate.of(2026, 12, 31);

    // 새 조건이 3월 1일에 시작하면 기존 조건은 2월 말일에 끝난다
    @Test
    void endBefore_setsEndToPreviousDay_whenNextStartGiven() {
        ContractTerm term = term(null, null);

        term.endBefore(LocalDate.of(2026, 3, 1));

        assertThat(term.getEndDate()).isEqualTo(LocalDate.of(2026, 2, 28));
    }

    // 렌트프리가 줄어든 종료일을 넘으면 종료일까지만 남긴다
    @Test
    void endBefore_cutsRentFree_whenItPassesNewEnd() {
        ContractTerm term = term(START, LocalDate.of(2026, 3, 31));

        term.endBefore(LocalDate.of(2026, 3, 1));

        assertRentFree(term, START, LocalDate.of(2026, 2, 28));
    }

    // 렌트프리가 통째로 줄어든 종료일 뒤에 있으면 없앤다
    @Test
    void endBefore_removesRentFree_whenItStartsAfterNewEnd() {
        ContractTerm term = term(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31));

        term.endBefore(LocalDate.of(2026, 3, 1));

        assertRentFree(term, null, null);
    }

    // 렌트프리가 줄어든 기간 안에 있으면 그대로 둔다
    @Test
    void endBefore_keepsRentFree_whenItEndsInTime() {
        ContractTerm term = term(START, LocalDate.of(2026, 1, 31));

        term.endBefore(LocalDate.of(2026, 3, 1));

        assertRentFree(term, START, LocalDate.of(2026, 1, 31));
    }

    // 정정은 임대료와 렌트프리만 바꾸고 기간과 만든 결재 번호는 그대로 둔다
    @Test
    void correct_changesOnlyRent_whenCorrection() {
        ContractTerm term = term(START, LocalDate.of(2026, 1, 31));

        term.correct(change(ContractChangeType.CORRECTION, 1_100_000, null, null));

        assertThat(term.getRent()).isEqualByComparingTo("1100000");
        assertRentFree(term, null, null);
        assertThat(term.getStartDate()).isEqualTo(START);
        assertThat(term.getEndDate()).isEqualTo(END);
    }

    private ContractTerm term(LocalDate freeStart, LocalDate freeEnd) {
        return ContractTerm.from(change(ContractChangeType.RENEWAL, 1_000_000, freeStart, freeEnd), 1L);
    }

    private ContractChangeRequest change(ContractChangeType type, long rent, LocalDate freeStart, LocalDate freeEnd) {
        return new ContractChangeRequest(100L, 10L, type, START, END, BigDecimal.valueOf(rent), freeStart, freeEnd, 2L);
    }

    private void assertRentFree(ContractTerm term, LocalDate freeStart, LocalDate freeEnd) {
        assertThat(term.getRentFreeStart()).isEqualTo(freeStart);
        assertThat(term.getRentFreeEnd()).isEqualTo(freeEnd);
    }
}
