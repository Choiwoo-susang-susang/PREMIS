/*
 1229_김암_월마감 Job이 대상 월을 집계하고, 집계가 거부되면 실패로 끝나는지 검증하는 테스트 구현
 1231_김암_집계한 뒤 NOI 변동 원인을 저장하는 순서와 실패 처리 테스트 추가
 */
package com.premis.batch.job;

import com.premis.domain.noi.service.MonthCloseService;
import com.premis.domain.noi.service.NoiDriverService;
import com.premis.domain.noi.service.NoiService;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
class MonthCloseJobTest {

    @Autowired
    private JobOperator jobOperator;

    @Autowired
    private Job monthCloseJob;

    @MockitoBean
    private NoiService noiService;

    @MockitoBean
    private NoiDriverService noiDriverService;

    @MockitoBean
    private MonthCloseService monthCloseService;

    // 파라미터로 넘긴 달을 집계하고 정상적으로 끝나는지 확인한다.
    @Test
    void aggregatesTargetMonth() throws Exception {
        var execution = run("2026-12");

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        verify(noiService).aggregateAndSaveAllMonthlyKpis(YearMonth.of(2026, 12));
    }

    // 마감 정보를 먼저 만들고, 집계하고 원인을 저장한 뒤, 검토 중으로 바꾸는 순서를 지킨다.
    @Test
    void runsStepsInOrder() throws Exception {
        var month = YearMonth.of(2026, 10);

        run("2026-10");

        var order = inOrder(monthCloseService, noiService, noiDriverService);
        order.verify(monthCloseService).prepareMonthClose(month);
        order.verify(noiService).aggregateAndSaveAllMonthlyKpis(month);
        order.verify(noiDriverService).saveAllDrivers(month);
        order.verify(monthCloseService).reviewMonthClose(month, null);
    }

    // 이미 확정된 달이라 집계가 거부되면 Job이 실패로 끝나는지 확인한다.
    @Test
    void failsWhenMonthIsLocked() throws Exception {
        when(noiService.aggregateAndSaveAllMonthlyKpis(YearMonth.of(2026, 11)))
                .thenThrow(new BusinessException(ErrorCode.MONTH_CLOSE_LOCKED));

        var execution = run("2026-11");

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.FAILED);
    }

    // 원인 저장 중 예상하지 못한 오류가 나면 Job이 실패하고 검토 중으로 바뀌지 않는다.
    @Test
    void failsWhenDriversCannotBeSaved() throws Exception {
        var month = YearMonth.of(2026, 9);
        doThrow(new IllegalStateException("원인 저장 실패")).when(noiDriverService).saveAllDrivers(month);

        var execution = run("2026-09");

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.FAILED);
        verify(monthCloseService, never()).reviewMonthClose(any(), any());
    }

    private JobExecution run(String targetMonth) throws Exception {
        var params = new JobParametersBuilder()
                .addString("targetMonth", targetMonth)
                .toJobParameters();
        return jobOperator.start(monthCloseJob, params);
    }
}
