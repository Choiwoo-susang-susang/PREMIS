package com.premis.batch.job;

/*
 1229_김암_월마감 실행 결과가 배치 실행 이력에 저장되는지 검증하는 테스트 구현
 */

import com.premis.batch.admin.BatchRunRepository;
import com.premis.batch.admin.BatchRunStatus;
import com.premis.domain.noi.entity.BuildingMonthKpi;
import com.premis.domain.noi.service.MonthCloseService;
import com.premis.domain.noi.service.NoiService;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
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
}
