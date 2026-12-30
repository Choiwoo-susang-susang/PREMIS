package com.premis.batch.job;
/*
*  1229_김암_월마감 Job을 실행하고 성공·실패 결과를 배치 실행 이력에 저장하는 서비스 구현
*  1230_김암_멈춘 실행 기록을 정리하고 시작하도록 변경
* */

import com.premis.batch.admin.BatchJobType;
import com.premis.batch.admin.BatchRun;
import com.premis.batch.admin.BatchRunRepository;
import com.premis.batch.admin.BatchRunService;
import com.premis.domain.noi.service.MonthCloseService;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;

import java.time.YearMonth;

@Service
@RequiredArgsConstructor
public class MonthCloseJobRunner {

    private final BatchRunRepository batchRunRepository;
    private final JobOperator jobOperator;
    private final Job monthCloseJob;
    private final MonthCloseService monthCloseService;
    private final TaskExecutor applicationTaskExecutor;
    private final BatchRunService batchRunService;

    // 재계산할 수 있는지 확인하고, 배치는 뒤에서 실행한 채로 바로 돌아온다.
    public BatchRun start(
            YearMonth targetMonth,
            Long triggeredBy
    ) {
        // 재계산할 수있는지 확인
        monthCloseService.validateRecalculable(targetMonth);

        // 이력저장
        var batchRun = saveRunning(targetMonth, triggeredBy);

        applicationTaskExecutor.execute(() -> execute(batchRun));

        return batchRun;
    }

    public BatchRun run(
            YearMonth targetMonth,
            Long triggeredBy
    ) {
        return execute(saveRunning(targetMonth, triggeredBy));
    }

    // 실행 중 상태로 이력을 저장한다.
    private BatchRun saveRunning(YearMonth targetMonth, Long triggeredBy){
        return batchRunService
                .start(BatchJobType.MONTH_CLOSE, targetMonth, triggeredBy);
    }

    // 배치를 실행하고 결과를 이력에 저장한다.
    private BatchRun execute(BatchRun batchRun) {
        try {
                var params = new JobParametersBuilder()
                        .addLong("batchRunId", batchRun.getId())
                        .addString("targetMonth", YearMonth
                                .from(batchRun.getTargetMonth())
                                .toString())
                        .toJobParameters();
                var execution = jobOperator.start(monthCloseJob, params);
                if (execution.getStatus() == BatchStatus.COMPLETED) {
                    batchRun.succeed(countProcessed(execution));
                } else {
                    batchRun.fail(findErrorMessage(execution));
                }
        } catch (Exception e) {
            batchRun.fail(e.getMessage());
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
