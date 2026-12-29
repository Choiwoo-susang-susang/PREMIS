/*
 1229_김암_배치 실행 이력의 시작, 성공, 실패 기록을 검증하는 단위 테스트 구현
 */

package com.premis.batch.admin;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

class BatchRunTest {

    // 시작하면 실행 중 상태로 만들어지고 대상 월은 1일로 저장된다.
    @Test
    void startsAsRunning() {
        var run = start();

        assertThat(run.getStatus()).isEqualTo(BatchRunStatus.RUNNING);
        assertThat(run.getTargetMonth()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(run.getStartedAt()).isNotNull();
        assertThat(run.getEndedAt()).isNull();
    }

    // 성공하면 처리 건수와 종료 시각이 기록된다.
    @Test
    void recordsSuccess() {
        var run = start();

        run.succeed(6);

        assertThat(run.getStatus()).isEqualTo(BatchRunStatus.SUCCESS);
        assertThat(run.getProcessedCount()).isEqualTo(6);
        assertThat(run.getEndedAt()).isNotNull();
        assertThat(run.getErrorMessage()).isNull();
    }

    // 실패하면 오류 내용과 종료 시각이 기록된다.
    @Test
    void recordsFailure() {
        var run = start();

        run.fail("이미 확정된 월입니다.");

        assertThat(run.getStatus()).isEqualTo(BatchRunStatus.FAILED);
        assertThat(run.getErrorMessage()).isEqualTo("이미 확정된 월입니다.");
        assertThat(run.getEndedAt()).isNotNull();
    }

    private BatchRun start() {
        return BatchRun.start(BatchJobType.MONTH_CLOSE, YearMonth.of(2026, 12), 1L);
    }
}