package com.premis.batch.admin;

/*
 * 1230_김주형_배치 수동 실행, 실행 이력 조회 생성
 */

import com.premis.batch.admin.dto.BatchRunRequest;
import com.premis.batch.admin.dto.BatchRunResponse;
import com.premis.batch.admin.dto.BatchRunStartResponse;
import com.premis.batch.job.MonthlyBillingJobRunner;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.common.PageResponse;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;

@Service
public class BatchAdminService {

    private final BatchRunService batchRunService;
    private final BatchRunRepository batchRunRepository;
    private final MonthlyBillingJobRunner monthlyBillingJobRunner;
    private final UserAccountRepository userAccountRepository;
    private final TaskExecutor taskExecutor;

    public BatchAdminService(BatchRunService batchRunService,
                             BatchRunRepository batchRunRepository,
                             MonthlyBillingJobRunner monthlyBillingJobRunner,
                             UserAccountRepository userAccountRepository,
                             @Qualifier("applicationTaskExecutor") TaskExecutor taskExecutor) {
        this.batchRunService = batchRunService;
        this.batchRunRepository = batchRunRepository;
        this.monthlyBillingJobRunner = monthlyBillingJobRunner;
        this.userAccountRepository = userAccountRepository;
        this.taskExecutor = taskExecutor;
    }

    // 이력 번호를 먼저 주고 청구는 그 후에 한다. 결과는 이력 조회로 확인한다
    public BatchRunStartResponse run(Jwt jwt, BatchRunRequest request) {
        if (request.jobType() != BatchJobType.MONTHLY_BILLING) {
            throw new BusinessException(ErrorCode.BATCH_NOT_SUPPORTED);
        }
        BatchRun batchRun = batchRunService.start(request.jobType(), request.targetMonth(), findUserId(jwt));
        taskExecutor.execute(() -> monthlyBillingJobRunner.execute(batchRun));
        return new BatchRunStartResponse(batchRun.getId());
    }

    public PageResponse<BatchRunResponse> getBatchRuns(BatchJobType jobType, YearMonth targetMonth,
                                                       BatchRunStatus status, int page, int size) {
        LocalDate month = targetMonth == null ? null : targetMonth.atDay(1);
        return PageResponse.of(batchRunRepository.search(jobType, month, status, PageRequest.of(page, size)) 
                .map(BatchRunResponse::from));
    }

    public BatchRunResponse getBatchRun(Long batchRunId) {
        return batchRunRepository.findById(batchRunId)
                .map(BatchRunResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.BATCH_RUN_NOT_FOUND));
    }

    private Long findUserId(Jwt jwt) {
        return userAccountRepository.findByKeycloakSub(jwt.getSubject())
                .map(UserAccount::getId)
                .orElseThrow(() -> new AccessDeniedException("user_account에 없는 사용자"));
    }
}
