package com.premis.batch.job;
/*
*  1229_김암_월마감 Job을 실행하고 성공·실패 결과를 배치 실행 이력에 저장하는 서비스 구현
* */

import com.premis.batch.admin.BatchJobType;
import com.premis.batch.admin.BatchRun;
import com.premis.batch.admin.BatchRunRepository;
import com.premis.batch.admin.BatchRunStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;

import java.time.YearMonth;

@Service
@RequiredArgsConstructor
public class MonthCloseJobRunner {

    private final BatchRunRepository batchRunRepository;
    private final JobOperator jobOperator;
    private final Job monthCloseJob;

    public BatchRun run(
            YearMonth targetMonth,
            Long triggeredBy
    ) throws JobExecutionException {
        var batchRun = batchRunRepository.save(BatchRun.start(
                BatchJobType.MONTH_CLOSE, targetMonth, triggeredBy
        ));

        var params = new JobParametersBuilder()
                .addLong("batchRunId",batchRun.getId())
                .addString("targetMonth", targetMonth.toString())
                .toJobParameters();
        var execution = jobOperator.start(monthCloseJob, params);

        if (execution.getStatus() == BatchStatus.COMPLETED) {
           batchRun.succeed(countProcessed(execution));
        } else {
            batchRun.fail(findErrorMessage(execution));
        }
        return batchRunRepository.save(batchRun);
    }

    // Step이 처리한 건수를 더한다.
    private int countProcessed(JobExecution execution) {
        return (int) execution
                .getStepExecutions()
                .stream()
                .mapToLong(StepExecution::getWriteCount)
                .sum();
    }
    // Job이 실패한 첫 번째 원인을 꺼낸다.
    private String findErrorMessage(JobExecution execution) {
        return execution.getAllFailureExceptions().stream()
                .map(Throwable::getMessage)
                .findFirst()
                .orElse("원인을 알 수 없는 오류입니다.");
    }
}
