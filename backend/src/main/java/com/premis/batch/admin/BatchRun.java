/*
 1229_김암_배치 실행의 대상 월, 상태, 처리 건수, 오류 내용을 기록하는 이력 엔티티 구현
 */

package com.premis.batch.admin;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;

@Getter
@Entity
@Table(name = "batch_run", schema = "app")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BatchRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false, length = 20)
    private BatchJobType jobType;

    @Column(name = "target_month", nullable = false)
    private LocalDate targetMonth;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private BatchRunStatus status;

    @Column(name = "triggered_by")
    private Long triggeredBy;

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt;

    @Column(name = "ended_at")
    private OffsetDateTime endedAt;

    @Column(name = "processed_count", nullable = false)
    private int processedCount;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public static BatchRun start(
            BatchJobType jobType,
            YearMonth targetMonth,
            Long triggeredBy
            ) {
        var now = OffsetDateTime.now();
        BatchRun run = new BatchRun();
        run.jobType = jobType;
        run.triggeredBy = triggeredBy;
        run.targetMonth = targetMonth.atDay(1);
        run.status = BatchRunStatus.RUNNING;
        run.startedAt = now;
        run.createdAt =now;
        return run;
    }

    public void succeed(int processedCount) {
        this.status = BatchRunStatus.SUCCESS;
        this.processedCount = processedCount;
        this.endedAt = OffsetDateTime.now();
    }

    public void fail(String errorMessage){
        this.status = BatchRunStatus.FAILED;
        this.errorMessage = errorMessage;
        this.endedAt = OffsetDateTime.now();
    }
}

