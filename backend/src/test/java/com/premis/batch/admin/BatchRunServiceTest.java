package com.premis.batch.admin;

/*
 * 1230_김주형_배치 이력 시작, 멈춘 이력 정리, 이력 검색 테스트 생성
 */

import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true")
@Import(BatchRunService.class)
class BatchRunServiceTest {

    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);
    private static final YearMonth JANUARY = YearMonth.of(2027, 1);

    @Autowired
    private BatchRunService batchRunService;
    @Autowired
    private BatchRunRepository batchRunRepository;

    @Test
    @DisplayName("같은 배치가 실행 중이면 새로 시작하지 않는다")
    void rejectsWhileRunning() {
        batchRunService.start(BatchJobType.MONTHLY_BILLING, DECEMBER, null);

        assertThatThrownBy(() -> batchRunService.start(BatchJobType.MONTHLY_BILLING, JANUARY, null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.BATCH_ALREADY_RUNNING));
    }

    @Test
    @DisplayName("다른 종류의 배치가 실행 중이면 시작할 수 있다")
    void allowsOtherJobType() {
        batchRunService.start(BatchJobType.MONTH_CLOSE, DECEMBER, null);

        assertThat(batchRunService.start(BatchJobType.MONTHLY_BILLING, DECEMBER, null).getStatus())
                .isEqualTo(BatchRunStatus.RUNNING);
    }

    @Test
    @DisplayName("1시간이 지나도 실행 중인 이력은 실패로 닫고 새로 시작한다")
    void closesStoppedRun() {
        BatchRun stopped = batchRunService.start(BatchJobType.MONTHLY_BILLING, DECEMBER, null);
        ReflectionTestUtils.setField(stopped, "startedAt", OffsetDateTime.now().minusMinutes(61));

        BatchRun next = batchRunService.start(BatchJobType.MONTHLY_BILLING, DECEMBER, 9L);

        assertThat(stopped.getStatus()).isEqualTo(BatchRunStatus.FAILED);
        assertThat(stopped.getErrorMessage()).contains("서버가 꺼져");
        assertThat(next.getStatus()).isEqualTo(BatchRunStatus.RUNNING);
        assertThat(next.getTriggeredBy()).isEqualTo(9L);
    }

    @Test
    @DisplayName("이력은 조건에 맞는 것만 최근 순서로 찾는다")
    void searchesRuns() {
        Long december = finish(BatchJobType.MONTHLY_BILLING, DECEMBER);
        Long january = finish(BatchJobType.MONTHLY_BILLING, JANUARY);
        Long close = finish(BatchJobType.MONTH_CLOSE, DECEMBER);

        assertThat(search(null, null, null)).containsExactly(close, january, december);
        assertThat(search(BatchJobType.MONTHLY_BILLING, null, null)).containsExactly(january, december);
        assertThat(search(null, DECEMBER.atDay(1), null)).containsExactly(close, december);
        assertThat(search(null, null, BatchRunStatus.FAILED)).isEmpty();
    }

    private Long finish(BatchJobType jobType, YearMonth month) {
        BatchRun run = batchRunService.start(jobType, month, null);
        run.succeed(1);
        return batchRunRepository.saveAndFlush(run).getId();
    }

    private Iterable<Long> search(BatchJobType jobType, LocalDate month, BatchRunStatus status) {
        return batchRunRepository.search(jobType, month, status, PageRequest.of(0, 20)).map(BatchRun::getId);
    }
}
