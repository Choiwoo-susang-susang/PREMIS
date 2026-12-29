/*
 1229_김암_대상 월의 건물별 KPI를 집계하고 저장하는 월마감 배치 Job과 Step 구현
 */

package com.premis.batch.job;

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
            Step monthCloseStep,
            Step monthCloseReviewStep
    ){
        return new JobBuilder("monthCloseJob", jobRepository)
                .start(monthCloseStep)
                .next(monthCloseReviewStep)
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
            NoiService noiService
            ) {
        return new StepBuilder("monthCloseReviewStep", jobRepository)
                .tasklet((contribution, chunkContext) ->
                {
                    var params = chunkContext.getStepContext()
                            .getJobParameters();
                    var month = (String)params.get("targetMonth");
                    var targetMonth = YearMonth.parse(month);
                    var batchRunId = (Long) params.get("batchRunId");
                    noiService.reviewMonthClose(targetMonth, batchRunId);
                    return RepeatStatus.FINISHED;
                })
                .build();
    }
}
