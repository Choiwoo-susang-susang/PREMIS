package com.premis.batch.job;

/*
 * 1229_김주형_월 청구 Job을 실행하고 결과를 배치 실행 이력에 저장
 */

import com.premis.batch.admin.BatchJobType;
import com.premis.batch.admin.BatchRun;
import com.premis.batch.admin.BatchRunRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;

import java.time.YearMonth;

@Slf4j
@Service
@RequiredArgsConstructor
public class MonthlyBillingJobRunner {

    private final BatchRunRepository batchRunRepository;
    private final JobOperator jobOperator;
    private final Job monthlyBillingJob;

    // 실행 기록을 남기면서 한 달치를 청구한다. triggeredBy는 수동으로 실행한 사용자이고, 자동이면 null
    public BatchRun run(YearMonth month, Long triggeredBy) {
        BatchRun batchRun = batchRunRepository.save(
                BatchRun.start(BatchJobType.MONTHLY_BILLING, month, triggeredBy));
        JobParameters params = new JobParametersBuilder()
                .addLong("batchRunId", batchRun.getId())
                .addString("targetMonth", month.toString())
                .toJobParameters();
        try {
            recordResult(batchRun, jobOperator.start(monthlyBillingJob, params));
        } catch (JobExecutionException e) {
            log.error("월 청구를 실행하지 못함: month={}", month, e);
            batchRun.fail("월 청구를 실행하지 못했습니다. " + e.getMessage());
        }
        return batchRunRepository.save(batchRun);
    }

    private void recordResult(BatchRun batchRun, JobExecution execution) {
        if (execution.getStatus() == BatchStatus.COMPLETED) {
            batchRun.succeed(countInvoices(execution));
        } else {
            batchRun.fail(findErrorMessage(execution));
        }
    }

    // Step이 만든 청구서 건수를 더한다
    private int countInvoices(JobExecution execution) {
        long count = 0;
        for (StepExecution step : execution.getStepExecutions()) {
            count += step.getWriteCount();
        }
        return (int) count;
    }

    // Job이 실패한 첫 번째 원인을 꺼낸다
    private String findErrorMessage(JobExecution execution) {
        return execution.getAllFailureExceptions().stream()
                .map(Throwable::getMessage)
                .findFirst()
                .orElse("원인을 알 수 없는 오류입니다.");
    }
}
