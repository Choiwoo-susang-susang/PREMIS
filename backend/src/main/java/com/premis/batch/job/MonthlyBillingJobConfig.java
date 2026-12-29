package com.premis.batch.job;

/*
 * 1229_김주형_월 청구 배치 Job과 Step 생성
 */

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MonthlyBillingJobConfig {

    @Bean
    public Job monthlyBillingJob(JobRepository jobRepository, Step monthlyBillingStep) {
        return new JobBuilder("monthlyBillingJob", jobRepository)
                .start(monthlyBillingStep)
                .build();
    }

    @Bean
    public Step monthlyBillingStep(JobRepository jobRepository, MonthlyBillingTasklet monthlyBillingTasklet) {
        return new StepBuilder("monthlyBillingStep", jobRepository)
                .tasklet(monthlyBillingTasklet)
                .build();
    }
}
