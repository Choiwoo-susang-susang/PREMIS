package com.premis.batch.admin.dto;

/*
 * 1230_김주형_배치 실행 이력 응답 생성
 */

import com.premis.batch.admin.BatchJobType;
import com.premis.batch.admin.BatchRun;
import com.premis.batch.admin.BatchRunStatus;

import java.time.OffsetDateTime;
import java.time.YearMonth;

// triggeredBy가 null이면 자동 실행이다. 실행 중이면 endedAt이 null이다
public record BatchRunResponse(
        Long batchRunId,
        BatchJobType jobType,
        YearMonth targetMonth,
        BatchRunStatus status,
        Long triggeredBy,
        OffsetDateTime startedAt,
        OffsetDateTime endedAt,
        int processedCount,
        String errorMessage
) {

    public static BatchRunResponse from(BatchRun run) {
        return new BatchRunResponse(run.getId(), run.getJobType(), YearMonth.from(run.getTargetMonth()),
                run.getStatus(), run.getTriggeredBy(), run.getStartedAt(), run.getEndedAt(),
                run.getProcessedCount(), run.getErrorMessage());
    }
}
