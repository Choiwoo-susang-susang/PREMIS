package com.premis.batch.admin;

/*
 * 1230_김주형_배치 수동 실행 테스트 생성
 */

import com.premis.batch.admin.dto.BatchRunRequest;
import com.premis.batch.job.MonthlyBillingJobRunner;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class BatchAdminServiceTest {

    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);

    @Mock
    private BatchRunService batchRunService;
    @Mock
    private BatchRunRepository batchRunRepository;
    @Mock
    private MonthlyBillingJobRunner monthlyBillingJobRunner;
    @Mock
    private UserAccountRepository userAccountRepository;

    // 뒤에서 할 일을 바로 하지 않고 모아 둔다
    private final List<Runnable> waiting = new ArrayList<>();
    private BatchAdminService batchAdminService;

    @BeforeEach
    void setUp() {
        batchAdminService = new BatchAdminService(batchRunService, batchRunRepository,
                monthlyBillingJobRunner, userAccountRepository, waiting::add);
    }

    @Test
    @DisplayName("청구가 끝나기를 기다리지 않고 이력 번호를 먼저 돌려준다")
    void returnsIdBeforeBilling() {
        Jwt jwt = givenAdmin();
        BatchRun started = BatchRun.start(BatchJobType.MONTHLY_BILLING, DECEMBER, 9L);
        ReflectionTestUtils.setField(started, "id", 7L);
        given(batchRunService.start(BatchJobType.MONTHLY_BILLING, DECEMBER, 9L)).willReturn(started);

        Long batchRunId = batchAdminService.run(jwt, new BatchRunRequest(BatchJobType.MONTHLY_BILLING, DECEMBER))
                .batchRunId();

        assertThat(batchRunId).isEqualTo(7L);
        verifyNoInteractions(monthlyBillingJobRunner);
        waiting.forEach(Runnable::run);
        verify(monthlyBillingJobRunner).execute(started);
    }

    @Test
    @DisplayName("월 청구가 아닌 배치는 이력을 만들지 않고 거부한다")
    void rejectsOtherJobs() {
        assertThatThrownBy(() -> batchAdminService.run(mock(Jwt.class),
                new BatchRunRequest(BatchJobType.LEASE_PAYMENT, DECEMBER)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.BATCH_NOT_SUPPORTED));
        verifyNoInteractions(batchRunService);
    }

    private Jwt givenAdmin() {
        Jwt jwt = mock(Jwt.class);
        UserAccount admin = mock(UserAccount.class);
        given(jwt.getSubject()).willReturn("admin-sub");
        given(admin.getId()).willReturn(9L);
        given(userAccountRepository.findByKeycloakSub("admin-sub")).willReturn(Optional.of(admin));
        return jwt;
    }
}
