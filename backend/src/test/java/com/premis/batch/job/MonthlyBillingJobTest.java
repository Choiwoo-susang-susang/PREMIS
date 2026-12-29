package com.premis.batch.job;

/*
 * 1229_김주형_한 달치 청구 배치 테스트 생성
 */

import com.premis.batch.admin.BatchRun;
import com.premis.batch.admin.BatchRunRepository;
import com.premis.batch.admin.BatchRunStatus;
import com.premis.domain.billing.service.BillingService;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractTermRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MonthlyBillingJobTest {

    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);

    @Mock
    private ContractTermRepository contractTermRepository;
    @Mock
    private BillingService billingService;
    @Mock
    private BatchRunRepository batchRunRepository;
    @InjectMocks
    private MonthlyBillingJob monthlyBillingJob;

    @BeforeEach
    void setUp() {
        given(batchRunRepository.save(any(BatchRun.class))).willAnswer(call -> call.getArgument(0));
    }

    @Test
    @DisplayName("조건을 계약별로 묶어 청구하고, 청구서를 만든 건수를 남긴다")
    void billsEachContract() {
        ContractTerm before = term(1L);
        ContractTerm after = term(1L);
        ContractTerm zero = term(2L);
        givenBillable(before, after, zero);
        given(billingService.createInvoice(eq(List.of(before, after)), eq(DECEMBER), any())).willReturn(true);
        given(billingService.createInvoice(eq(List.of(zero)), eq(DECEMBER), any())).willReturn(false);

        BatchRun result = monthlyBillingJob.run(DECEMBER, null);

        assertThat(result.getStatus()).isEqualTo(BatchRunStatus.SUCCESS);
        assertThat(result.getProcessedCount()).isEqualTo(1);
        assertThat(result.getTargetMonth()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(result.getEndedAt()).isNotNull();
    }

    @Test
    @DisplayName("한 계약이 실패해도 나머지는 청구하고, 실패한 계약 번호를 남긴다")
    void continuesAfterFailure() {
        ContractTerm broken = term(1L);
        ContractTerm normal = term(2L);
        givenBillable(broken, normal);
        given(billingService.createInvoice(eq(List.of(broken)), eq(DECEMBER), any()))
                .willThrow(new IllegalStateException("호실 없음"));
        given(billingService.createInvoice(eq(List.of(normal)), eq(DECEMBER), any())).willReturn(true);

        BatchRun result = monthlyBillingJob.run(DECEMBER, null);

        verify(billingService).createInvoice(eq(List.of(normal)), eq(DECEMBER), any());
        assertThat(result.getStatus()).isEqualTo(BatchRunStatus.FAILED);
        assertThat(result.getErrorMessage()).contains("1건 청구").contains("[1]");
    }

    @Test
    @DisplayName("대상을 찾다가 실패해도 실행 중으로 남지 않는다")
    void recordsFailureOfSearch() {
        given(contractTermRepository.findBillable(any(), any())).willThrow(new IllegalStateException("DB 연결 끊김"));

        BatchRun result = monthlyBillingJob.run(DECEMBER, 9L);

        assertThat(result.getStatus()).isEqualTo(BatchRunStatus.FAILED);
        assertThat(result.getErrorMessage()).contains("DB 연결 끊김");
        assertThat(result.getTriggeredBy()).isEqualTo(9L);
    }

    private void givenBillable(ContractTerm... terms) {
        given(contractTermRepository.findBillable(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .willReturn(List.of(terms));
    }

    private ContractTerm term(Long contractId) {
        ContractTerm term = mock(ContractTerm.class);
        given(term.getContractId()).willReturn(contractId);
        return term;
    }
}
