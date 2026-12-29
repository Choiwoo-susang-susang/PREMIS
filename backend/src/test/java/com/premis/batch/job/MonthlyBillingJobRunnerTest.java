package com.premis.batch.job;

/*
 * 1229_김주형_월 청구 Job 실행과 실행 이력 테스트 생성
 */

import com.premis.batch.admin.BatchRun;
import com.premis.batch.admin.BatchRunRepository;
import com.premis.batch.admin.BatchRunStatus;
import com.premis.domain.billing.service.BillingService;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractTermRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class MonthlyBillingJobRunnerTest {

    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);

    @Autowired
    private MonthlyBillingJobRunner monthlyBillingJobRunner;
    @Autowired
    private BatchRunRepository batchRunRepository;
    @MockitoBean
    private ContractTermRepository contractTermRepository;
    @MockitoBean
    private BillingService billingService;

    @Test
    @DisplayName("조건을 계약별로 묶어 청구하고, 청구서를 만든 건수를 남긴다")
    void billsEachContract() {
        ContractTerm before = term(1L);
        ContractTerm after = term(1L);
        ContractTerm zero = term(2L);
        givenBillable(before, after, zero);
        given(billingService.createInvoice(eq(List.of(before, after)), eq(DECEMBER), any())).willReturn(true);
        given(billingService.createInvoice(eq(List.of(zero)), eq(DECEMBER), any())).willReturn(false);

        BatchRun saved = runAndFind(null);

        verify(billingService).createInvoice(List.of(before, after), DECEMBER, saved.getId());
        assertThat(saved.getStatus()).isEqualTo(BatchRunStatus.SUCCESS);
        assertThat(saved.getProcessedCount()).isEqualTo(1);
        assertThat(saved.getEndedAt()).isNotNull();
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

        BatchRun saved = runAndFind(null);

        verify(billingService).createInvoice(List.of(normal), DECEMBER, saved.getId());
        assertThat(saved.getStatus()).isEqualTo(BatchRunStatus.FAILED);
        assertThat(saved.getErrorMessage()).isEqualTo("1건 청구, 청구하지 못한 계약 번호: [1]");
    }

    @Test
    @DisplayName("대상을 찾다가 실패해도 실행 중으로 남지 않는다")
    void recordsFailureOfSearch() {
        given(contractTermRepository.findBillable(any(), any())).willThrow(new IllegalStateException("DB 연결 끊김"));

        BatchRun saved = runAndFind(9L);

        assertThat(saved.getStatus()).isEqualTo(BatchRunStatus.FAILED);
        assertThat(saved.getErrorMessage()).contains("DB 연결 끊김");
        assertThat(saved.getTriggeredBy()).isEqualTo(9L);
    }

    @Test
    @DisplayName("같은 달을 다시 실행해도 거부되지 않고 이력이 새로 쌓인다")
    void allowsRunningSameMonthAgain() {
        BatchRun first = runAndFind(null);
        BatchRun second = runAndFind(null);

        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(second.getStatus()).isEqualTo(BatchRunStatus.SUCCESS);
    }

    private BatchRun runAndFind(Long triggeredBy) {
        Long id = monthlyBillingJobRunner.run(DECEMBER, triggeredBy).getId();
        return batchRunRepository.findById(id).orElseThrow();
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
