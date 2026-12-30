package com.premis.batch.job;

/*
 1229_김암_월마감 배치가 끝나면 마감 정보가 검토 중으로 만들어지는지 실제 서비스로 검증하는 테스트 구현
 */

import com.premis.batch.admin.BatchRunStatus;
import com.premis.domain.noi.entity.MonthCloseStatus;
import com.premis.domain.noi.repository.MonthCloseRepository;
import com.premis.domain.noi.service.MonthCloseService;
import com.premis.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class MonthCloseJobFlowTest {

    @Autowired
    private MonthCloseJobRunner monthCloseJobRunner;

    @Autowired
    private MonthCloseRepository monthCloseRepository;

    @Autowired
    private MonthCloseService monthCloseService;

    // 처음 실행하면 마감 정보가 새로 만들어지고 배치 실행과 연결된다.
    @Test
    void createsMonthCloseInReview() throws Exception {
        var month = YearMonth.of(2026, 12);

        var batchRun = monthCloseJobRunner.run(month, null);

        var monthClose = monthCloseRepository.findById(month.atDay(1)).orElseThrow();
        assertThat(batchRun.getStatus()).isEqualTo(BatchRunStatus.SUCCESS);
        assertThat(monthClose.getStatus()).isEqualTo(MonthCloseStatus.REVIEW);
        assertThat(monthClose.getBatchRunId()).isEqualTo(batchRun.getId());
    }

    // 확정된 월을 다시 실행하면 실패로 기록되고 확정 상태는 그대로 남는다.
    @Test
    void keepsLockedMonthWhenRunAgain() throws Exception {
        var month = YearMonth.of(2026, 11);
        var first = monthCloseJobRunner.run(month, null);
        monthCloseService.confirmMonthClose(month, 10L);

        var second = monthCloseJobRunner.run(month, null);

        var monthClose = monthCloseRepository.findById(month.atDay(1)).orElseThrow();
        assertThat(second.getStatus()).isEqualTo(BatchRunStatus.FAILED);
        assertThat(second.getErrorMessage()).isEqualTo(ErrorCode.MONTH_CLOSE_LOCKED.getMessage());
        assertThat(monthClose.getStatus()).isEqualTo(MonthCloseStatus.LOCKED);
        assertThat(monthClose.getBatchRunId()).isEqualTo(first.getId());
    }
}
