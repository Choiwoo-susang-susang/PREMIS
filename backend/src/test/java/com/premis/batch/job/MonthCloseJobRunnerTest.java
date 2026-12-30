package com.premis.batch.job;

/*
 1229_김암_월마감 실행 결과가 배치 실행 이력에 저장되는지 검증하는 테스트 구현
 1230_김암_배치를 뒤에서 실행하고 바로 돌아오는지 검증 추가
 1230_김암_실행 중이면 거절하고 멈춘 이력은 닫고 시작하는지 검증 추가
 */

import com.premis.batch.admin.BatchJobType;
import com.premis.batch.admin.BatchRun;
import com.premis.batch.admin.BatchRunRepository;
import com.premis.batch.admin.BatchRunStatus;
import com.premis.domain.noi.entity.BuildingMonthKpi;
import com.premis.domain.noi.service.MonthCloseService;
import com.premis.domain.noi.service.NoiService;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class MonthCloseJobRunnerTest {

    private static final YearMonth MONTH = YearMonth.of(2026, 12);

    @Autowired
    private MonthCloseJobRunner monthCloseJobRunner;

    @Autowired
    private BatchRunRepository batchRunRepository;

    @MockitoBean
    private NoiService noiService;

    @MockitoBean
    private MonthCloseService monthCloseService;

    // 앞 테스트가 남긴 실행 중 이력이 다음 테스트를 막지 않도록 비운다.
    @BeforeEach
    void setUp() {
        batchRunRepository.deleteAll();
    }

    // 집계가 끝나면 성공 상태와 집계한 건물 수가 이력에 저장된다.
    @Test
    void savesSuccessHistory() throws Exception {
        var kpis = List.of(mock(BuildingMonthKpi.class), mock(BuildingMonthKpi.class));
        when(noiService.aggregateAndSaveAllMonthlyKpis(MONTH)).thenReturn(kpis);

        var id = monthCloseJobRunner.run(MONTH, null).getId();

        var saved = batchRunRepository.findById(id).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(BatchRunStatus.SUCCESS);
        assertThat(saved.getProcessedCount()).isEqualTo(2);
        assertThat(saved.getEndedAt()).isNotNull();
    }

    // 집계가 실패해도 실패 상태와 원인이 이력에 남는다.
    @Test
    void savesFailureHistory() throws Exception {
        when(noiService.aggregateAndSaveAllMonthlyKpis(MONTH))
                .thenThrow(new BusinessException(ErrorCode.MONTH_CLOSE_LOCKED));

        var id = monthCloseJobRunner.run(MONTH, null).getId();

        var saved = batchRunRepository.findById(id).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(BatchRunStatus.FAILED);
        assertThat(saved.getErrorMessage()).isEqualTo(ErrorCode.MONTH_CLOSE_LOCKED.getMessage());
    }

    // 같은 달을 다시 실행해도 거부되지 않고 이력이 새로 쌓인다.
    @Test
    void allowsRunningSameMonthAgain() throws Exception {
        var first = monthCloseJobRunner.run(MONTH, null);
        var second = monthCloseJobRunner.run(MONTH, null);

        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(second.getStatus()).isEqualTo(BatchRunStatus.SUCCESS);
    }

    // 배치가 끝나기 전에 바로 돌아오고, 배치는 뒤에서 끝까지 실행된다.
    @Test
    void startReturnsBeforeBatchFinishes() {
        var finishBatch = new CountDownLatch(1);
        when(noiService.aggregateAndSaveAllMonthlyKpis(MONTH)).thenAnswer(invocation -> {
            finishBatch.await(5, TimeUnit.SECONDS);
            return List.of(mock(BuildingMonthKpi.class));
        });

        var id = monthCloseJobRunner.start(MONTH, null).getId();

        assertThat(statusOf(id)).isEqualTo(BatchRunStatus.RUNNING);
        finishBatch.countDown();
        await().atMost(5, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(statusOf(id)).isEqualTo(BatchRunStatus.SUCCESS));
    }

    // 재계산할 수 없는 월이면 이력을 남기지 않고 거절한다.
    @Test
    void startSavesNothingWhenRejected() {
        var before = batchRunRepository.count();
        doThrow(new BusinessException(ErrorCode.MONTH_CLOSE_LOCKED))
                .when(monthCloseService).validateRecalculable(MONTH);

        assertThatThrownBy(() -> monthCloseJobRunner.start(MONTH, null))
                .isInstanceOf(BusinessException.class);

        assertThat(batchRunRepository.count()).isEqualTo(before);
    }

    // 월마감이 아직 실행 중이면 새로 시작하지 않고 거절한다.
    @Test
    void startIsRejectedWhileRunning() {
        saveRunningStartedAt(OffsetDateTime.now().minusMinutes(10));
        var before = batchRunRepository.count();

        assertThatThrownBy(() -> monthCloseJobRunner.start(MONTH, null))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.BATCH_ALREADY_RUNNING));

        assertThat(batchRunRepository.count()).isEqualTo(before);
    }

    // 서버가 꺼져 1시간 넘게 실행 중으로 남은 이력은 실패로 닫고 새로 시작한다.
    @Test
    void startClosesStoppedRunAndRunsAgain() {
        var stoppedId = saveRunningStartedAt(OffsetDateTime.now().minusHours(2));

        var id = monthCloseJobRunner.start(MONTH, null).getId();

        assertThat(statusOf(stoppedId)).isEqualTo(BatchRunStatus.FAILED);
        await().atMost(5, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(statusOf(id)).isEqualTo(BatchRunStatus.SUCCESS));
    }

    // 지정한 시각에 시작해 아직 실행 중인 월마감 이력을 남긴다.
    private Long saveRunningStartedAt(OffsetDateTime startedAt) {
        var run = BatchRun.start(BatchJobType.MONTH_CLOSE, MONTH, null);
        ReflectionTestUtils.setField(run, "startedAt", startedAt);
        return batchRunRepository.save(run).getId();
    }

    private BatchRunStatus statusOf(Long id) {
        return batchRunRepository.findById(id).orElseThrow().getStatus();
    }
}
