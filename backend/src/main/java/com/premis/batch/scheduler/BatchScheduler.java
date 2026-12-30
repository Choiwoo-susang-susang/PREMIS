package com.premis.batch.scheduler;

/*
 * 1229_김주형_매월 1일 월 청구 자동 실행 생성
 */

import com.premis.batch.job.MonthlyBillingJobRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.time.ZoneId;

@Component
public class BatchScheduler {

    private static final String SEOUL = "Asia/Seoul";

    private final MonthlyBillingJobRunner monthlyBillingJobRunner;

    public BatchScheduler(MonthlyBillingJobRunner monthlyBillingJobRunner) {
        this.monthlyBillingJobRunner = monthlyBillingJobRunner;
    }

    // 매월 1일 새벽 1시(한국 시간)에 그 달 청구를 만든다
    @Scheduled(cron = "0 0 1 1 * *", zone = SEOUL)
    public void runMonthlyBilling() {
        monthlyBillingJobRunner.run(YearMonth.now(ZoneId.of(SEOUL)), null);
    }
}
