/*
 1229_김암_대상 월의 건물별 KPI를 집계하고 저장하는 월마감 배치 Job과 Step 구현
 1231_김암_NOI 변동 원인 저장 STEP추가
 */

package com.premis.batch.job;

import com.premis.domain.noi.service.MonthCloseService;
import com.premis.domain.noi.service.NoiDriverService;
import com.premis.domain.noi.service.NoiService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.YearMonth;

@Slf4j
@Configuration
public class MonthCloseJobConfig {

    @Bean
    public Job monthCloseJob(
            JobRepository jobRepository,
            Step monthClosePrepareStep,
            Step monthCloseStep,
            Step monthCloseReviewStep,
            Step monthCloseDriverStep
    ) {
        return new JobBuilder("monthCloseJob", jobRepository)
                .start(monthClosePrepareStep)
                .next(monthCloseStep)
                .next(monthCloseDriverStep)
                .next(monthCloseReviewStep)
                .build();
    }

    // 집계 결과가 마감 정보를 참조하므로, 집계보다 먼저 마감 정보를 만든다.
    @Bean
    public Step monthClosePrepareStep(
            JobRepository jobRepository,
            MonthCloseService monthCloseService
    ) {
        return new StepBuilder("monthClosePrepareStep", jobRepository)
                .tasklet((contribution, chunkContext) -> {
                    var params = chunkContext.getStepContext()
                            .getJobParameters();
                    var targetMonth = YearMonth.parse((String) params.get("targetMonth"));
                    monthCloseService.prepareMonthClose(targetMonth);
                    return RepeatStatus.FINISHED;
                })
                .build();
    }

    @Bean
    public Step monthCloseStep(
            JobRepository jobRepository,
            NoiService noiService
    ) {
        return new StepBuilder("monthCloseStep", jobRepository)
                .tasklet((contribution, chunkContext) -> {
                    var value = (String) chunkContext
                            .getStepContext()
                            .getJobParameters()
                            .get("targetMonth");
                    var targetMonth = YearMonth.parse(value);
                    var aggregateKpi = noiService.aggregateAndSaveAllMonthlyKpis(targetMonth);
                    contribution.incrementWriteCount(aggregateKpi.size());
                    log.info("{}월마감 집계 {}건", targetMonth, aggregateKpi.size());
                    return RepeatStatus.FINISHED;
                })
                .build();
    }

    @Bean
    public Step monthCloseReviewStep(
            JobRepository jobRepository,
            MonthCloseService monthCloseService) {
        return new StepBuilder("monthCloseReviewStep", jobRepository)
                .tasklet((contribution, chunkContext) ->
                {
                    var params = chunkContext.getStepContext()
                            .getJobParameters();
                    var month = (String) params.get("targetMonth");
                    var targetMonth = YearMonth.parse(month);
                    var batchRunId = (Long) params.get("batchRunId");
                    monthCloseService.reviewMonthClose(targetMonth, batchRunId);
                    return RepeatStatus.FINISHED;
                })
                .build();
    }

    @Bean
    public Step monthCloseDriverStep(
            JobRepository jobRepository,
            NoiDriverService noiDriverService
    ) {
        return new StepBuilder("monthCloseDriverStep", jobRepository)
                .tasklet((contribution, chunkContext) -> {
                    var params = chunkContext.getStepContext()
                            .getJobParameters();
                    var targetMonth = YearMonth.parse((String) params.get("targetMonth"));
                    noiDriverService.saveAllDrivers(targetMonth);
                    return RepeatStatus.FINISHED;
                })
                .build();
    }
}
