package com.premis.batch.scheduler;

/*
 * 1229_김주형_월 청구 실행 시각 테스트 생성
 */

import com.premis.batch.job.MonthlyBillingJobRunner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class BatchSchedulerTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Test
    @DisplayName("월 청구는 매월 1일 새벽 1시(한국 시간)에 실행된다")
    void runsOnFirstDayOfMonth() throws NoSuchMethodException {
        Scheduled schedule = BatchScheduler.class.getMethod("runMonthlyBilling").getAnnotation(Scheduled.class);
        ZonedDateTime now = ZonedDateTime.of(2026, 12, 29, 15, 0, 0, 0, SEOUL);

        ZonedDateTime next = CronExpression.parse(schedule.cron()).next(now);

        assertThat(schedule.zone()).isEqualTo("Asia/Seoul");
        assertThat(next).isEqualTo(ZonedDateTime.of(2027, 1, 1, 1, 0, 0, 0, SEOUL));
    }

    @Test
    @DisplayName("자동 실행은 이번 달을 청구하고 실행한 사용자는 비워 둔다")
    void billsCurrentMonth() {
        MonthlyBillingJobRunner job = mock(MonthlyBillingJobRunner.class);

        new BatchScheduler(job).runMonthlyBilling();

        verify(job).run(YearMonth.now(SEOUL), null);
    }
}
