package com.premis.batch.admin;

/*
 * 1230_김주형_배치 실행 이력 시작, 멈춘 이력 정리 생성
 */

import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.YearMonth;

@Service
@RequiredArgsConstructor
public class BatchRunService {

    // 배치는 몇 분이면 끝난다. 이 시간이 지나도 실행 중이면 서버가 꺼져 멈춘 것으로 본다
    private static final int STOPPED_AFTER_HOURS = 1;

    private final BatchRunRepository batchRunRepository;

    // 실행 중 이력을 만든다. 같은 배치가 돌고 있으면 거부한다
    @Transactional
    public BatchRun start(BatchJobType jobType, YearMonth month, Long triggeredBy) {
        batchRunRepository.findByJobTypeAndStatus(jobType, BatchRunStatus.RUNNING)
                .ifPresent(this::closeStopped);
        return batchRunRepository.save(BatchRun.start(jobType, month, triggeredBy));
    }

    // 멈춘 이력은 실패로 처리하고 닫는다. 아직 돌고 있을 가능성이 있으면 새로 시작하지 않는다
    private void closeStopped(BatchRun running) {
        if (running.getStartedAt().isAfter(OffsetDateTime.now().minusHours(STOPPED_AFTER_HOURS))) {
            throw new BusinessException(ErrorCode.BATCH_ALREADY_RUNNING);
        }
        running.fail("서버가 꺼져 끝내지 못했습니다.");
        // 새 이력을 넣기 전에 먼저 DB에 반영. 실행 중이 2건이 되면 DB에서 거부
        batchRunRepository.saveAndFlush(running);
    }
}
